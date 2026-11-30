package ticket;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Pattern;

/** Control：協調取號流程（CRC Card 2），檢查順序依 FR1.2。 */
public class TicketManager {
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

    /**
     * 依 FR1.2 順序協調取號：①開放時間 → ②輸入格式 → ③手機重複。
     * 成功：回傳取號完成畫面資料（由 buildConfirmationInfo 整理）。
     * 失敗時丟出例外，例外訊息即要顯示給顧客的錯誤訊息：
     *   IllegalArgumentException：輸入格式錯誤（UCD S-1 1a–3a），回到步驟 3 讓顧客重填；
     *   IllegalStateException：其他錯誤（UCD 4a、6a），流程結束。
     */
    public synchronized String takeTicket(String mobileNumber, String email, String queueCode) {
        mobileNumber = mobileNumber == null ? "" : mobileNumber.trim();
        email = email == null ? "" : email.trim();
        LocalDateTime now = LocalDateTime.now();

        // ① 系統開放時間（UCD 4a：流程結束）
        if (!store.isWithinTicketHours(now)) {
            throw new IllegalStateException("不可取號");
        }
        // ② 輸入格式（UCD S-1 1a–3a：回到步驟 3 重填）
        String error = validateInput(mobileNumber, email);
        if (!error.isEmpty()) {
            throw new IllegalArgumentException(error);
        }
        // ③ 手機號碼是否已有有效號碼（UCD 6a：流程結束）
        if (hasActiveTicket(mobileNumber)) {
            throw new IllegalStateException("本手機號碼已取號，不可重複取號");
        }

        Queue queue = findQueue(queueCode);
        if (queue == null) {
            throw new IllegalStateException("不可取號");
        }
        // 圖上只在顯示表單前重置（UCD 步驟 1）；若表單是 7:00 前開啟、7:00 後才送出，
        // 那次重置會被跳過，所以發號前再確認一次，避免號碼接續前一天。
        queue.resetIfNeeded(now);
        if (!queue.hasNumberLeft()) {
            throw new IllegalStateException("此隊伍今日號碼已發完，請電話聯絡店家");
        }
        String checkInCode = generateCheckInCode();
        if (checkInCode == null) {
            throw new IllegalStateException("今日報到驗證碼已用完，請電話聯絡店家");
        }

        Ticket ticket = queue.issueTicket(mobileNumber, email, checkInCode);
        tickets.add(ticket);

        emailSender.sendTicketEmail(ticket); // 不回傳；成功或失敗都不中斷流程
        return buildConfirmationInfo(ticket, queue);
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
        for (Ticket t : tickets) { // 循序圖：loop for each Ticket issued earlier
            String code = t.getCheckInCode();
            LocalDateTime issuedTime = t.getIssuedTime();
            if (issuedTime.toLocalDate().equals(today)) {
                used.add(code);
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
    private String buildConfirmationInfo(Ticket ticket, Queue queue) {
        // 呼叫順序依循序圖：Ticket → Queue → Store
        String ticketNumber = ticket.getTicketNumber();
        String checkInCode = ticket.getCheckInCode();
        LocalDateTime issuedTime = ticket.getIssuedTime();
        String partySizeRange = queue.getPartySizeRange();
        String storeInfo = store.getStoreInfo();

        return "候位號碼：" + ticketNumber + "\n"
             + "報到驗證碼：" + checkInCode + "\n"
             + storeInfo + "\n"
             + "用餐人數：" + partySizeRange + " 人\n"
             + "取號時間：" + issuedTime.format(
                     java.time.format.DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm:ss"));
    }

    // ---- 以下為「email 連結開啟取號完成頁」用的輔助方法 ----
    // 屬於 Send Email Notification use case（循序圖以 Ref 表示），不在 Take Ticket 的 Class Diagram 上。

    /** 依 ticketId 取得取號完成畫面資料（email 內連結用）；找不到回傳 null。 */
    public synchronized String getConfirmationInfo(long ticketId) {
        for (Ticket t : tickets) {
            if (t.getTicketId() == ticketId) {
                return buildConfirmationInfo(t, findQueueOf(t));
            }
        }
        return null;
    }

    /** 由候位號碼開頭字母（A/B/C）取回該 Ticket 所屬隊伍。 */
    private Queue findQueueOf(Ticket ticket) {
        return findQueue(ticket.getTicketNumber().substring(0, 1));
    }
}
