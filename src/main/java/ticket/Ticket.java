package ticket;

import java.time.LocalDateTime;

/** Entity：候位號碼（CRC Card 5）。 */
public class Ticket {
    // status 值與名詞對照表一致
    public static final String PENDING_CHECK_IN = "Pending Check-in";
    public static final String WAITING = "Waiting";
    public static final String CALLED = "Called";
    public static final String SEATED = "Seated";
    public static final String CANCELLED = "Cancelled";

    private static long nextId = 1; // {static} 所有 Ticket 共用

    private Long ticketId;
    // Queue issues Ticket 關聯（不當成一般屬性）。類別圖沒有 getQueue()，
    // 所以 email 連結頁改由 TicketManager.findQueueOf() 以號碼字首找回隊伍。
    private Queue queue;
    private String ticketNumber;
    private String checkInCode;
    private String mobileNumber;
    private String email;
    private String status;
    private LocalDateTime issuedTime;

    /** 建立候位號碼：產生 ticketId、預設「待報到」、記錄取號時間（FR1.8）。 */
    public Ticket(Queue queue, String ticketNumber, String checkInCode,
                  String mobileNumber, String email) {
        synchronized (Ticket.class) {
            this.ticketId = nextId++;
        }
        this.queue = queue;
        this.ticketNumber = ticketNumber;
        this.checkInCode = checkInCode;
        this.mobileNumber = mobileNumber;
        this.email = email;
        this.status = PENDING_CHECK_IN;
        this.issuedTime = LocalDateTime.now();
    }

    public Long getTicketId() { return ticketId; }
    public String getTicketNumber() { return ticketNumber; }
    public String getCheckInCode() { return checkInCode; }
    public String getMobileNumber() { return mobileNumber; }
    public String getEmail() { return email; }
    public String getStatus() { return status; }
    public LocalDateTime getIssuedTime() { return issuedTime; }
}
