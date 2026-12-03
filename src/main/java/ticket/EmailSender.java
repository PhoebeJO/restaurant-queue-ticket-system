package ticket;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Boundary：與外部郵件系統的介面（CRC Card 6）。不保存任何紀錄。
 * 只用 Java 內建功能寄信（不需要額外套件）。
 * SMTP 設定從 config.properties 或同名環境變數讀取（環境變數優先）：SMTP_HOST、SMTP_PORT（465 或 587）、SMTP_USER、SMTP_PASS、MAIL_FROM。
 */
public class EmailSender {
    private String confirmationPageUrl; // 例如 http://localhost:8080/ticket/

    public EmailSender(String confirmationPageUrl) {
        this.confirmationPageUrl = confirmationPageUrl;
    }

    /**
     * 寄送取號成功 email。不回傳結果，寄信失敗也不影響取號（FR1.10.1）。
     * 在背景執行緒寄送，不拖慢取號完成畫面。
     */
    public void sendTicketEmail(Ticket ticket) {
        String to = ticket.getEmail();
        String subject = "【候位系統】取號成功通知 " + ticket.getTicketNumber();
        String body = "候位號碼：" + ticket.getTicketNumber() + "\n"
                + "報到驗證碼：" + ticket.getCheckInCode() + "\n"
                + "取號完成頁面：" + buildConfirmationLink(ticket);

        Thread t = new Thread(() -> send(to, subject, body), "email-sender");
        t.setDaemon(true);
        t.start();
    }

    /** 用頁面網址與 ticketId 組出取號完成畫面連結。 */
    private String buildConfirmationLink(Ticket ticket) {
        return confirmationPageUrl + ticket.getTicketId();
    }

    // ------------------------------------------------------------------
    // 以下為 SMTP 寄信細節
    // ------------------------------------------------------------------
    private void send(String to, String subject, String body) {
        String host = Main.setting("SMTP_HOST", "");
        if (host == null || host.isBlank()) {
            System.out.println("[EmailSender] 未設定 SMTP_HOST，不實際寄信。信件內容：\n"
                    + "To: " + to + "\nSubject: " + subject + "\n" + body + "\n");
            return;
        }
        int port = Integer.parseInt(envOr("SMTP_PORT", "587"));
        String user = envOr("SMTP_USER", "");
        String pass = envOr("SMTP_PASS", "");
        String from = envOr("MAIL_FROM", user);

        try {
            Socket socket;
            if (port == 465) { // 一連線就加密
                socket = SSLSocketFactory.getDefault().createSocket(host, port);
            } else {           // 587：先明文連線，再用 STARTTLS 升級加密
                socket = new Socket(host, port);
            }
            socket.setSoTimeout(15000);
            Smtp smtp = new Smtp(socket);
            smtp.expect(220);
            smtp.cmd("EHLO localhost", 250);
            if (port != 465) {
                smtp.cmd("STARTTLS", 220);
                SSLSocket ssl = (SSLSocket) ((SSLSocketFactory) SSLSocketFactory.getDefault())
                        .createSocket(socket, host, port, true);
                ssl.startHandshake();
                smtp = new Smtp(ssl);
                smtp.cmd("EHLO localhost", 250);
            }
            smtp.cmd("AUTH LOGIN", 334);
            smtp.cmd(b64(user), 334);
            smtp.cmd(b64(pass), 235);
            smtp.cmd("MAIL FROM:<" + from + ">", 250);
            smtp.cmd("RCPT TO:<" + to + ">", 250);
            smtp.cmd("DATA", 354);
            String msg = "From: " + from + "\r\n"
                    + "To: " + to + "\r\n"
                    + "Subject: =?UTF-8?B?" + b64(subject) + "?=\r\n"
                    + "MIME-Version: 1.0\r\n"
                    + "Content-Type: text/plain; charset=UTF-8\r\n"
                    + "Content-Transfer-Encoding: base64\r\n\r\n"
                    + Base64.getMimeEncoder().encodeToString(body.getBytes(StandardCharsets.UTF_8))
                    + "\r\n.";
            smtp.cmd(msg, 250);
            smtp.cmd("QUIT", 221);
            socket.close();
            System.out.println("[EmailSender] 已寄出：" + to);
        } catch (Exception e) {
            // FR1.10.1：寄信失敗，取號流程仍然完成
            System.err.println("[EmailSender] 寄信失敗：" + e.getMessage());
        }
    }

    /** 簡單的 SMTP 對話：送出一行指令，檢查伺服器回應碼。 */
    private static class Smtp {
        private final BufferedReader in;
        private final OutputStream out;

        Smtp(Socket s) throws Exception {
            in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
            out = s.getOutputStream();
        }

        void cmd(String line, int expected) throws Exception {
            out.write((line + "\r\n").getBytes(StandardCharsets.UTF_8));
            out.flush();
            expect(expected);
        }

        void expect(int expected) throws Exception {
            String line;
            do { // 多行回應的格式為 "250-..."，最後一行為 "250 ..."
                line = in.readLine();
                if (line == null) throw new Exception("SMTP 連線中斷");
            } while (line.length() > 3 && line.charAt(3) == '-');
            if (!line.startsWith(String.valueOf(expected))) {
                throw new Exception("SMTP 回應錯誤：" + line);
            }
        }
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String envOr(String key, String fallback) {
        return Main.setting(key, fallback);
    }
}
