package ticket;

import java.time.LocalDateTime;

/** Entity：隊伍（CRC Card 4）。A 隊 1–2 人、B 隊 3–4 人、C 隊 5–7 人，各隊各自編號。 */
public class Queue {
    private static final int MAX_NUMBER = 999;

    private Long queueId;
    private String queueCode;
    private Integer minPartySize;
    private Integer maxPartySize;
    private Integer lastNumber;
    private LocalDateTime lastResetTime;

    public Queue(Long queueId, String queueCode, int minPartySize, int maxPartySize) {
        this.queueId = queueId;
        this.queueCode = queueCode;
        this.minPartySize = minPartySize;
        this.maxPartySize = maxPartySize;
        this.lastNumber = 0;
        this.lastResetTime = LocalDateTime.now();
    }

    public String getQueueCode() { return queueCode; }

    public String getPartySizeRange() { return minPartySize + "–" + maxPartySize; }

    /** 在本隊伍發出新的候位號碼（呼叫 Ticket constructor）。 */
    public synchronized Ticket issueTicket(String mobileNumber, String email, String checkInCode) {
        String number = nextTicketNumber();
        return new Ticket(this, number, checkInCode, mobileNumber, email);
    }

    /** 產生本隊伍下一個候位號碼，例如 B005。
     *  FR1.6：每隊每日最多 999 號，實務上不會發生，程式僅做防護；
     *  超過時丟出 IllegalStateException，取號流程結束（網頁顯示「此隊伍今日號碼已發完」）。 */
    private String nextTicketNumber() {
        if (lastNumber >= MAX_NUMBER) {
            throw new IllegalStateException("此隊伍今日號碼已發完，請電話聯絡店家");
        }
        lastNumber++;
        return String.format("%s%03d", queueCode, lastNumber);
    }

    /** 上次重置早於「最近一次 7:00」就重置（FR1.6）。 */
    public synchronized void resetIfNeeded(LocalDateTime now) {
        LocalDateTime threshold = now.toLocalDate().atTime(7, 0);
        if (now.isBefore(threshold)) {
            threshold = threshold.minusDays(1); // 還沒到今天 7:00，以昨天 7:00 為準
        }
        if (lastResetTime.isBefore(threshold)) {
            resetNumber();
        }
    }

    /** 號碼歸零，從 001 重新開始，並更新 lastResetTime。 */
    private void resetNumber() {
        lastNumber = 0;
        lastResetTime = LocalDateTime.now();
    }
}
