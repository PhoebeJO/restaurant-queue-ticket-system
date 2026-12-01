# 餐廳即時取號系統（UC-01 Take Ticket）

只實作「取號 + 寄送取號成功 email」。取號完成頁上的「取消候位號碼」「查看候位組數」按鈕按下後顯示「此功能尚未開放」（本次不實作）。
資料存在記憶體中，重啟後清空（需求不使用資料庫）。不需要任何額外套件。

## 用 VS Code 執行（建議）
1. 安裝擴充功能「Extension Pack for Java」（Microsoft）。若提示沒有 JDK，依提示安裝 JDK 17 以上。
2. File → Open Folder，開啟「取號系統」這個資料夾（一定要開這一層，程式才找得到 config.properties）。
3. 打開 `src/main/java/ticket/Main.java`，按 `main` 上方的「Run」或「Debug」。
4. 終端機出現「取號網頁已啟動」後，瀏覽器會自動開啟 http://localhost:8080/
5. 除錯：在行號左邊點一下設中斷點，用「Debug」執行，就能逐步看變數。
6. 停止：按上方紅色方塊（Shift+F5）。再次執行前要先停止，否則 8080 埠會被佔用。

## Windows 命令列
已安裝 JDK 並加入 PATH 時，雙擊 `run.bat`。

## 設定：config.properties
第一次使用：把 `config.example.properties` 複製一份，改名為 `config.properties`，再依需要填入寄信設定。
沒有 config.properties 也能執行（使用預設值，不寄信、只在 11:00–20:30 可取號）。

展示模式、埠號、寄信設定都在 `config.properties`，改完重新執行即可。
填了 Gmail 應用程式密碼後，這個檔案不要傳給別人或上傳 GitHub。

## 測試注意事項
- 同一支手機號碼只能持有一張有效號碼，要測試號碼累積請換不同手機號碼。
- 取號完成頁重新整理時，瀏覽器會詢問是否重新送出；若送出會顯示「本手機號碼已取號，不可重複取號」，屬正常行為，可用 email 內的連結重新開啟完成頁。

## 檔案與 CRC 對應
TicketWebPage（Boundary）、TicketManager（Control）、Store / Queue / Ticket（Entity）、EmailSender（Boundary）。
