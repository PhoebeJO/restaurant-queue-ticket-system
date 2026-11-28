package ticket;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

/** Control：協調取號流程（CRC Card 2），檢查順序依 FR1.2。 */
public class TicketManager {
    /** takeTicket 的結果：失敗時有 errorMessage，成功時有 ticket。 */
    public record TakeTicketResult(String errorMessage, Ticket ticket) {
        public boolean isSuccess() { return ticket != null; }
    }

    private static final Pattern MOBILE = Pattern.compile("^09\\d{8}$");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private final Store store;
    private final EmailSender emailSender;
    private final List<Queue> queues = new ArrayList<>(); // A、B、C 三隊
    private final List<Ticket> tickets = new ArrayList<>(); // 所有已發出的 Ticket
    private final Random random = new Random();

    public TicketManager(Store store, EmailSender emailSender) {
        this.store = store;
        this.emailSender = emailSender;
        queues.add(new Queue(1L, "A", 1, 2));
        queues.add(new Queue(2L, "B", 3, 4));
        queues.add(new Queue(3L, "C", 5, 7));
    }

    /** 顯示取號表單前，請三個隊伍視需要重置號碼（FR1.6）。 */
    public void resetQueuesIfNeeded() {
        LocalDateTime now = LocalDateTime.now();
        for (Queue q : queues) {
            q.resetIfNeeded(now);
        }
    }

    /** 依 FR1.2 順序協調取號：①開放時間 → ②輸入格式 → ③手機重複。 */
    public synchronized TakeTicketResult takeTicket(String mobileNumber, String email, String queueCode) {
        mobileNumber = mobileNumber == null ? "" : mobileNumber.trim();
        email = email == null ? "" : email.trim();

        // ① 系統開放時間
        if (!store.isWithinTicketHours(LocalDateTime.now())) {
            return new TakeTicketResult("不可取號", null);
        }
        // ② 輸入格式
        String error = validateInput(mobileNumber, email);
        if (!error.isEmpty()) {
            return new TakeTicketResult(error, null);
        }
        // ③ 手機號碼是否已有有效號碼
        if (hasActiveTicket(mobileNumber)) {
            return new TakeTicketResult("本手機號碼已取號，不可重複取號", null);
        }

        Queue queue = findQueue(queueCode);
        if (queue == null || !queue.hasNumberLeft()) {
            return new TakeTicketResult("此隊伍今日號碼已發完，請電話聯絡店家", null);
        }
        String checkInCode = generateCheckInCode();
        if (checkInCode == null) {
            return new TakeTicketResult("今日報到驗證碼已用完，請電話聯絡店家", null);
        }

        Ticket ticket = queue.issueTicket(mobileNumber, email, checkInCode);
        tickets.add(ticket);

        emailSender.sendTicketEmail(ticket); // 不回傳；成功或失敗都不中斷流程
        return new TakeTicketResult("", ticket);
    }

    /** 檢查欄位與格式，回傳錯誤訊息；通過時回傳空字串。 */
    private String validateInput(String mobileNumber, String email) {
        if (mobileNumber.isEmpty() || email.isEmpty()) {
            return "請填寫所有欄位";
        }
        if (!MOBILE.matcher(mobileNumber).matches()) {
            return "手機號碼格式錯誤，請重新填寫";
        }
        if (!EMAIL.matcher(email).matches()) {
            return "Email 格式錯誤，請重新填寫";
        }
        return "";
    }

    /** 該手機號碼是否已持有待報到、候位中或已叫號的號碼。 */
    private boolean hasActiveTicket(String mobileNumber) {
        for (Ticket t : tickets) {
            if (t.getMobileNumber().equals(mobileNumber)) {
                String s = t.getStatus();
                if (Ticket.PENDING_CHECK_IN.equals(s) || Ticket.WAITING.equals(s) || Ticket.CALLED.equals(s)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 依隊伍代碼（A/B/C）找出隊伍。 */
    private Queue findQueue(String queueCode) {
        for (Queue q : queues) {
            if (q.getQueueCode().equals(queueCode)) {
                return q;
            }
        }
        return null;
    }

    /** 產生當天不重複的 4 位數報到驗證碼；全部用完回傳 null。 */
    private String generateCheckInCode() {
        java.time.LocalDate today = LocalDateTime.now().toLocalDate();
        java.util.Set<String> used = new java.util.HashSet<>();
        for (Ticket t : tickets) {
            if (t.getIssuedTime().toLocalDate().equals(today)) {
                used.add(t.getCheckInCode());
            }
        }
        if (used.size() >= 10000) {
            return null;
        }
        String code;
        do {
            code = String.format("%04d", random.nextInt(10000));
        } while (used.contains(code));
        return code;
    }

    /** 整理取號完成畫面資料（每行「標籤：內容」）。 */
    public String buildConfirmationInfo(Ticket ticket, Queue queue) {
        return "候位號碼：" + ticket.getTicketNumber() + "\n"
             + "報到驗證碼：" + ticket.getCheckInCode() + "\n"
             + store.getStoreInfo() + "\n"
             + "用餐人數：" + queue.getPartySizeRange() + " 人\n"
             + "取號時間：" + ticket.getIssuedTime().format(
                     java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"));
    }

    // ---- 以下為「連結開啟取號完成頁」需要的輔助方法（CRC 未列，見說明） ----

    /** 依 ticketId 找 Ticket（email 內連結用）；找不到回傳 null。 */
    public synchronized Ticket findTicket(long ticketId) {
        for (Ticket t : tickets) {
            if (t.getTicketId() == ticketId) {
                return t;
            }
        }
        return null;
    }

    /** 由候位號碼開頭字母（A/B/C）取回該 Ticket 所屬隊伍。 */
    public Queue findQueueOf(Ticket ticket) {
        return findQueue(ticket.getTicketNumber().substring(0, 1));
    }
}
