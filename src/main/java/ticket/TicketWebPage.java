package ticket;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Boundary：取號網頁（CRC Card 1）。只負責顯示與接收輸入，流程交給 TicketManager。
 * 路由：GET /  取號表單；POST /ticket  送出取號並直接顯示取號完成畫面；GET /ticket/{id}  email 連結開啟取號完成畫面。
 */
public class TicketWebPage {
    /** 本次不實作的按鈕：按下後在頁面下方顯示「此功能尚未開放」。 */
    private static final String NOT_AVAILABLE_JS =
            "document.getElementById('notice').textContent='此功能尚未開放'";

    private final TicketManager manager;
    private final int port;

    public TicketWebPage(TicketManager manager, int port) {
        this.manager = manager;
        this.port = port;
    }

    public void start() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::route);
        server.start();
        System.out.println("取號網頁已啟動：http://localhost:" + port + "/");
    }

    private void route(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            String method = ex.getRequestMethod();
            if (path.equals("/") && method.equals("GET")) {
                showTicketForm(ex);
            } else if (path.equals("/ticket") && method.equals("POST")) {
                submitTicketRequest(ex);
            } else if (path.startsWith("/ticket/") && method.equals("GET")) {
                showLinkedConfirmation(ex, path.substring("/ticket/".length()));
            } else {
                send(ex, 404, page("找不到頁面", "<p class=\"msg\">找不到頁面</p><p><a href=\"/\">回到取號頁面</a></p>"));
            }
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, page("系統錯誤", "<p class=\"msg\">系統發生錯誤，請稍後再試。</p>"));
        }
    }

    // ------------------------------------------------------------------
    // CRC：showTicketForm — 顯示表單前先請 TicketManager 視需要重置號碼
    // ------------------------------------------------------------------
    public void showTicketForm(HttpExchange ex) throws IOException {
        manager.resetQueuesIfNeeded();
        send(ex, 200, renderForm("", "", "A", null));
    }

    // ------------------------------------------------------------------
    // CRC：submitTicketRequest — 接收手機、email、人數按鈕(A/B/C)，轉交 TicketManager
    // ------------------------------------------------------------------
    public void submitTicketRequest(HttpExchange ex) throws IOException {
        Map<String, String> form = parseForm(ex);
        String mobile = form.getOrDefault("mobileNumber", "");
        String email = form.getOrDefault("email", "");
        String queueCode = form.getOrDefault("queueCode", "A");

        try {
            String info = manager.takeTicket(mobile, email, queueCode);
            showConfirmation(ex, info);
        } catch (IllegalArgumentException e) {
            // 輸入格式錯誤（UCD S-1 1a–3a）或隊伍代碼錯誤（防護）：回到步驟 3，保留已輸入內容讓顧客重填
            showError(ex, e.getMessage(), mobile, email, queueCode);
        } catch (IllegalStateException e) {
            // 不可取號、已持有號碼等（UCD 4a、6a）：顯示訊息後流程結束
            showError(ex, e.getMessage());
        }
    }

    // CRC：showError — 顯示錯誤訊息，流程結束（活動圖：Show "Ticket not available" / "Already has a Ticket" → 結束）
    public void showError(HttpExchange ex, String message) throws IOException {
        send(ex, 200, page("無法取號",
                "<h1>無法取號</h1><p class=\"error\">" + esc(message) + "</p>"
                + "<p><a href=\"/\">回到取號頁面</a></p>"));
    }

    // CRC：showError — 顯示錯誤訊息並回到輸入步驟（活動圖：Show error message → 回到輸入）
    public void showError(HttpExchange ex, String message, String mobile, String email, String queueCode)
            throws IOException {
        send(ex, 200, renderForm(mobile, email, queueCode, message));
    }

    // ------------------------------------------------------------------
    // CRC：showConfirmation — 顯示取號完成畫面，加上 FR1.9.6–1.9.11 的固定文字與按鈕
    // ------------------------------------------------------------------
    public void showConfirmation(HttpExchange ex, String info) throws IOException {
        StringBuilder rows = new StringBuilder();
        for (String line : info.split("\n")) {
            int i = line.indexOf('：');
            String label = line.substring(0, i);
            String value = line.substring(i + 1);
            boolean big = label.equals("候位號碼") || label.equals("報到驗證碼");
            rows.append("<tr><th>").append(esc(label)).append("</th><td")
                .append(big ? " class=\"big\"" : "").append(">")
                .append(esc(value)).append("</td></tr>");
        }

        String body = "<h1>取號完成</h1>"
            + "<p class=\"remind\">請截圖保存候位號碼與報到驗證碼。</p>"
            + "<table>" + rows + "</table>"
            + "<h2>取號說明</h2>"
            + "<p>每支手機號碼同時只能持有一張有效候位號碼牌，取號後 3 小時內未報到，號碼將自動取消。"
            + "開放取號時間為 11:00–20:30；人數若在 8 位以上，請電話聯絡店家，以為您安排座位。</p>"
            + "<h2>報到規則說明</h2>"
            + "<p>請於取號後 3 小時內、20:30 前到店，在店內平板輸入 4 位數報到驗證碼以完成報到。"
            + "若您尚未報到，並且在您候位號碼之後的顧客已完成現場報到且入座，系統將會自動取消您的候位號碼，屆時請重新取號。"
            + "另外提醒您，現場報到後，候位號碼無法自行取消，您可以讓其過號後自動取消。</p>"
            + "<h2>叫號規則說明</h2>"
            + "<p>已現場報到的顧客將依候位號碼順序叫號，叫號時會寄送 email 通知。"
            + "若叫號後 3 分鐘內未入座，您的候位號碼將自動取消，需重新取號。</p>"
            // 本次不實作的兩個按鈕，按下都在頁面上顯示「此功能尚未開放」：
            // 查看候位組數依 FR2.2；取消候位號碼比照 FR2.2（Cancel Ticket 本次不實作）
            + "<div class=\"actions\">"
            + "<button type=\"button\" class=\"secondary\" onclick=\"" + NOT_AVAILABLE_JS + "\">取消候位號碼</button>"
            + "<button type=\"button\" class=\"secondary\" onclick=\"" + NOT_AVAILABLE_JS + "\">查看候位組數</button>"
            + "</div>"
            + "<p id=\"notice\" class=\"notice\" role=\"status\"></p>";
        send(ex, 200, page("取號完成", body));
    }

    // email 連結：GET /ticket/{id}，依 ticketId 重新顯示取號完成畫面（Send Email Notification 用）
    private void showLinkedConfirmation(HttpExchange ex, String idText) throws IOException {
        String info = null;
        try {
            info = manager.getConfirmationInfo(Long.parseLong(idText));
        } catch (NumberFormatException ignored) { }
        if (info == null) {
            send(ex, 404, page("找不到候位號碼",
                    "<p class=\"msg\">找不到此候位號碼。</p><p><a href=\"/\">回到取號頁面</a></p>"));
            return;
        }
        showConfirmation(ex, info);
    }

    // ------------------------------------------------------------------
    // 取號表單
    // ------------------------------------------------------------------
    private String renderForm(String mobile, String email, String queueCode, String error) {
        String[][] options = {{"A", "1–2 人"}, {"B", "3–4 人"}, {"C", "5–7 人"}};
        // 正常操作只有三個按鈕，不會送出其他代碼，此為防護。
        String safeCode = (queueCode.equals("A") || queueCode.equals("B") || queueCode.equals("C"))
                ? queueCode : "A";
        StringBuilder sizes = new StringBuilder();
        for (String[] o : options) {
            boolean checked = o[0].equals(safeCode);
            sizes.append("<label class=\"size\"><input type=\"radio\" name=\"queueCode\" value=\"")
                 .append(o[0]).append("\"").append(checked ? " checked" : "").append("><span>")
                 .append(o[1]).append("</span></label>");
        }
        // 錯誤訊息可能有多則（手機與 email 格式皆錯），以換行分隔，每則顯示一行
        String errorHtml = (error == null || error.isEmpty())
                ? "" : "<p class=\"error\">" + esc(error).replace("\n", "<br>") + "</p>";

        String body = "<h1>線上取號</h1>"
            + errorHtml
            + "<form method=\"post\" action=\"/ticket\">"
            + "<label for=\"mobileNumber\">手機號碼</label>"
            + "<input id=\"mobileNumber\" name=\"mobileNumber\" type=\"text\" inputmode=\"numeric\" "
            + "placeholder=\"09xxxxxxxx\" value=\"" + esc(mobile) + "\">"
            + "<label for=\"email\">Email</label>"
            + "<input id=\"email\" name=\"email\" type=\"text\" placeholder=\"name@example.com\" value=\""
            + esc(email) + "\">"
            + "<label>用餐人數</label>"
            + "<div class=\"sizes\">" + sizes + "</div>"
            + "<p class=\"hint\">8 人以上請電話聯絡店家</p>"
            + "<button type=\"submit\">確認</button>"
            + "</form>";
        return page("線上取號", body);
    }

    // ------------------------------------------------------------------
    // 共用版型：白底、簡約
    // ------------------------------------------------------------------
    private String page(String title, String body) {
        return "<!DOCTYPE html><html lang=\"zh-Hant\"><head><meta charset=\"UTF-8\">"
            + "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">"
            + "<title>" + esc(title) + "</title><style>"
            + "*{box-sizing:border-box}"
            + "body{margin:0;background:#fff;color:#222;font-family:-apple-system,'Noto Sans TC','Microsoft JhengHei',sans-serif;line-height:1.6}"
            + "main{max-width:460px;margin:0 auto;padding:40px 20px}"
            + "h1{font-size:24px;margin:0 0 24px}"
            + "h2{font-size:16px;margin:28px 0 6px}"
            + "label{display:block;font-size:14px;margin:18px 0 6px;color:#555}"
            + "input[type=text]{width:100%;padding:11px 12px;font-size:16px;border:1px solid #ccc;border-radius:6px}"
            + "input[type=text]:focus{outline:none;border-color:#222}"
            + ".sizes{display:flex;gap:8px}"
            + ".size{flex:1;margin:0}"
            + ".size input{position:absolute;opacity:0}"
            + ".size span{display:block;text-align:center;padding:11px 0;border:1px solid #ccc;border-radius:6px;cursor:pointer;color:#222}"
            + ".size input:checked+span{background:#222;color:#fff;border-color:#222}"
            + ".size input:focus-visible+span{outline:2px solid #888;outline-offset:2px}"
            + ".hint{font-size:13px;color:#777;margin:8px 0 0}"
            + "button{display:block;width:100%;margin-top:24px;padding:13px;font-size:16px;border:1px solid #222;border-radius:6px;background:#222;color:#fff;cursor:pointer}"
            + "button.secondary{background:#fff;color:#222;margin-top:0}"
            + ".actions{display:flex;gap:8px;margin-top:28px}"
            + ".error{margin:0 0 4px;padding:10px 12px;border:1px solid #d33;border-radius:6px;color:#d33;font-size:14px}"
            + ".remind{margin:0 0 16px;font-size:14px;color:#d33}"
            + "table{width:100%;border-collapse:collapse}"
            + "th,td{text-align:left;padding:10px 0;border-bottom:1px solid #eee;font-size:15px;vertical-align:top}"
            + "th{width:36%;font-weight:normal;color:#777}"
            + "td.big{font-size:26px;font-weight:bold;letter-spacing:2px}"
            + "p{margin:0 0 8px;font-size:14px}"
            + ".msg{font-size:16px}"
            + ".notice{margin:12px 0 0;font-size:14px;color:#d33;text-align:center;min-height:1em}"
            + ".demo{background:#fff4d6;color:#7a5600;font-size:13px;text-align:center;padding:6px 12px}"
            + "</style></head><body>" + demoBanner() + "<main>" + body + "</main></body></html>";
    }

    /** 展示模式（TICKET_DEMO=1）時，在每頁上方標示「不限制系統開放時間」，避免誤以為沒有時間檢查。 */
    private String demoBanner() {
        return "1".equals(Main.setting("TICKET_DEMO", ""))
                ? "<div class=\"demo\">展示模式：不限制系統開放時間（正式運作為 11:00–20:30）</div>"
                : "";
    }

    // ------------------------------------------------------------------
    // 小工具
    // ------------------------------------------------------------------
    private Map<String, String> parseForm(HttpExchange ex) throws IOException {
        String raw = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> map = new HashMap<>();
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) continue;
            int i = pair.indexOf('=');
            String k = URLDecoder.decode(i < 0 ? pair : pair.substring(0, i), StandardCharsets.UTF_8);
            String v = i < 0 ? "" : URLDecoder.decode(pair.substring(i + 1), StandardCharsets.UTF_8);
            map.put(k, v);
        }
        return map;
    }

    private void send(HttpExchange ex, int status, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
