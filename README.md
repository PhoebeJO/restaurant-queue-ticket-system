# 餐廳即時取號系統（UC-01 Take Ticket）

## 簡介

只實作 UC-01 取號，以及取號成功後寄送確認 email。  
未設定 SMTP 時，信件內容改印在終端機，不影響取號流程。

取號完成頁上的「取消候位號碼」「查看候位組數」按鈕按下後會顯示「此功能尚未開放」（本次不實作）。

## 系統需求

- JDK 17 以上
- 不需要其他套件

## 執行方式

### 方式一：VS Code（Windows / Mac 皆適用，建議）

1. 安裝擴充功能「Extension Pack for Java」（Microsoft）。若提示沒有 JDK，依提示安裝 JDK 17 以上。
2. File → Open Folder，開啟**專案根目錄**（看得到 `src` 與 `README.md` 的那一層）。
3. 開啟 `src/main/java/ticket/Main.java`，按 `main` 上方的「Run」或「Debug」。
4. 終端機出現「取號網頁已啟動」後，開啟瀏覽器前往 http://localhost:8080/
5. 停止：按上方紅色方塊（Shift+F5）。再次執行前要先停止，否則埠號會被佔用。

### 方式二：Windows 命令列

已安裝 JDK 並加入 PATH 時，雙擊 `run.bat`。

## 設定：config.properties

第一次使用：把 `config.example.properties` 複製一份，改名為 `config.properties`，再依需要調整。  
沒有 `config.properties` 也能執行（使用預設值）。

| 設定項 | 預設值 | 說明 |
|--------|--------|------|
| `TICKET_DEMO` | `0`（範本檔設為 1） | `1` = 展示模式，不限制開放時間；`0` = 正式模式，只在 11:00–20:30 可取號 |
| `PORT` | `8080` | 網頁埠號 |
| `SMTP_HOST` | （空白） | SMTP 主機位址，空白時不寄信，信件內容印在終端機 |
| `SMTP_PORT` | `587` | SMTP 埠號 |
| `SMTP_USER` | （空白） | SMTP 帳號（Gmail 請填完整 Gmail 位址） |
| `SMTP_PASS` | （空白） | SMTP 密碼（Gmail 請用「應用程式密碼」16 碼，不是登入密碼） |
| `MAIL_FROM` | （空白） | 寄件人 email |

沒有 config.properties 時為正式模式，只在 11:00–20:30 可取號。

填了 Gmail 應用程式密碼後，`config.properties` 不要傳給別人或上傳 GitHub。

## 測試注意事項

- **開放時間**：正式模式（`TICKET_DEMO=0`）只在 11:00–20:30 可取號，其他時間一律顯示「不可取號」；展示模式（`TICKET_DEMO=1`）不限時間，頁面上方會有黃色標示。
- **無資料庫**：資料存在程式執行期間的記憶體中。程式不重開，號碼會持續累積（可重新整理或開新分頁繼續取號）；關閉程式後資料清空，號碼從 001 重新開始。
- **手機號碼唯一**：同一支手機號碼只能持有一張有效號碼。測試累積號碼請換不同手機號碼。
- **取號完成頁重新整理**：瀏覽器會詢問是否重新送出；若送出，會顯示「本手機號碼已取號，不可重複取號」，屬正常行為。可用 email 內的連結（`/ticket/{id}`）重新開啟完成頁，不會重複取號。
- **未實作功能**：「取消候位號碼」「查看候位組數」按鈕按下顯示「此功能尚未開放」。

## 已知限制

若顧客前一天開啟取號頁未送出、隔天開放時間內才送出，且此次送出為當天第一個請求（即送出前沒有任何人開啟過表單），號碼可能接續前一天。組內已評估此情況發生機率低，接受此限制。

## 檔案與 CRC 對應

TicketWebPage（Boundary）、TicketManager（Control）、Store / Queue / Ticket（Entity）、EmailSender（Boundary）。
