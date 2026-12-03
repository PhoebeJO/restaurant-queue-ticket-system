package ticket;

import java.time.LocalTime;
import java.util.TimeZone;

/**
 * 啟動入口。設定寫在專案資料夾的 config.properties（環境變數同名時以環境變數為準）：
 * PORT、BASE_URL、TICKET_DEMO、SMTP_HOST / SMTP_PORT / SMTP_USER / SMTP_PASS / MAIL_FROM。
 */
public class Main {
    private static final java.util.Properties CONFIG = new java.util.Properties();

    public static void main(String[] args) throws Exception {
        loadConfig();
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Taipei"));

        int port = Integer.parseInt(envOr("PORT", "8080"));
        String baseUrl = envOr("BASE_URL", "http://localhost:" + port);
        boolean demo = "1".equals(setting("TICKET_DEMO", ""));

        // 展示模式：系統開放時間設為全天（00:00～23:59），方便隨時展示；正式為 11:00（含）～20:30（不含）
        LocalTime ticketStart = demo ? LocalTime.MIN : LocalTime.of(11, 0);
        LocalTime ticketEnd = demo ? LocalTime.MAX : LocalTime.of(20, 30);
        if (demo) System.out.println("【展示模式】不限制系統開放時間");

        Store store = new Store(1L, "示範餐廳", "台北市示範路 1 號",
                LocalTime.of(11, 0), LocalTime.of(21, 0), ticketStart, ticketEnd);
        EmailSender emailSender = new EmailSender(baseUrl + "/ticket/");
        TicketManager manager = new TicketManager(store, emailSender);

        new TicketWebPage(manager, port).start();
        openBrowser("http://localhost:" + port + "/");
    }

    /** 伺服器啟動後才開啟瀏覽器，避免網頁比伺服器先開而連不上。 */
    private static void openBrowser(String url) {
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().browse(new java.net.URI(url));
            }
        } catch (Exception e) {
            System.out.println("請自行用瀏覽器開啟：" + url);
        }
    }

    /** 讀取設定：先看環境變數，再看 config.properties；都沒有就用預設值。 */
    public static String setting(String key, String fallback) {
        String v = System.getenv(key);
        if (v == null || v.isBlank()) v = CONFIG.getProperty(key);
        return (v == null || v.isBlank()) ? fallback : v.trim();
    }

    private static void loadConfig() {
        java.nio.file.Path p = java.nio.file.Path.of("config.properties");
        if (!java.nio.file.Files.exists(p)) {
            System.out.println("找不到 config.properties，使用預設設定（目前資料夾：" + p.toAbsolutePath().getParent() + "）");
            return;
        }
        try (java.io.Reader r = java.nio.file.Files.newBufferedReader(p, java.nio.charset.StandardCharsets.UTF_8)) {
            CONFIG.load(r);
        } catch (Exception e) {
            System.out.println("config.properties 讀取失敗：" + e.getMessage());
        }
    }

    private static String envOr(String key, String fallback) {
        return setting(key, fallback);
    }
}
