package ticket;

import java.time.LocalDateTime;
import java.time.LocalTime;

/** Entity：店家（CRC Card 3）。保存營業時間與系統開放時間。 */
public class Store {
    private Long storeId;
    private String storeName;
    private String address;
    private LocalTime openTime;        // 營業開始 11:00
    private LocalTime closeTime;       // 營業結束 21:00
    private LocalTime ticketStartTime; // 系統開放 11:00（含）；展示模式時由 Main 設為全天
    private LocalTime ticketEndTime;   // 系統結束 20:30（不含）；展示模式時由 Main 設為全天

    public Store(Long storeId, String storeName, String address,
                 LocalTime openTime, LocalTime closeTime,
                 LocalTime ticketStartTime, LocalTime ticketEndTime) {
        this.storeId = storeId;
        this.storeName = storeName;
        this.address = address;
        this.openTime = openTime;
        this.closeTime = closeTime;
        this.ticketStartTime = ticketStartTime;
        this.ticketEndTime = ticketEndTime;
    }

    /** 現在是否在系統開放時間內：11:00（含）～ 20:30（不含）。 */
    public boolean isWithinTicketHours(LocalDateTime now) {
        LocalTime t = now.toLocalTime();
        return !t.isBefore(ticketStartTime) && t.isBefore(ticketEndTime);
    }

    /** 取號完成畫面用：店名、地址、今日營業時間（每行「標籤：內容」）。 */
    public String getStoreInfo() {
        return "店名：" + storeName + "\n"
             + "地址：" + address + "\n"
             + "今日營業時間：" + openTime + "–" + closeTime;
    }
}
