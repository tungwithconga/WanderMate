# Việc cần làm

Trạng thái: Chờ → Đang làm (ghi tên nhánh) → Chờ duyệt (ghi link PR) → Xong

| # | Việc | Bên làm | Trạng thái |
|---|---|---|---|
| 1 | Áp bản vá tràn ngang trên điện thoại (`fix-mobile.patch`) | Antigravity | Xong |
| 2 | Thời tiết không hiện trên bản thật | Antigravity | Xong |
| 3 | Đánh dấu "đã chuyển tiền" – backend | Antigravity | Chờ duyệt (https://github.com/tungwithconga/WanderMate/pull/6) |
| 4 | Đánh dấu "đã chuyển tiền" – giao diện | Claude | Chờ việc 3 |
| 5 | Dữ liệu điểm nổi bật cho 6 điểm đến | Claude | Chờ |
| 6 | Trộn điểm nổi bật vào kết quả tìm kiếm | Antigravity | Chờ việc 5 |
| 7 | Hiện giờ mở cửa và loại món bằng tiếng Việt | Claude | Chờ |
| 8 | Chia tiền không đều | Chưa giao | Sau khi nộp bài |
| 9 | Nâng Spring Boot 3.3 lên bản còn hỗ trợ | Chưa giao | Sau khi nộp bài |

## Chi tiết

### 2. Thời tiết
Ngày 30/12/2026, bản thật báo "Chưa lấy được dự báo thời tiết" cho cả chuyến 2–4/1 và 13–16/1.
Theo `WeatherService.forecast` trên `main` (892c800), chuyến 13–16/1 có ngày vượt mốc 16 ngày nên không thể trả `Optional.empty()`,
tức là không thể sinh cảnh báo đó. Khả năng cao Render đang chạy bản cũ.
- So commit đang chạy trên Render với `main`; nếu khác, nhờ Tùng bấm Manual Deploy.
- Nếu vẫn lỗi, tìm `Không lấy được dự báo thời tiết` trong log và xử lý theo lý do ghi ở đó. Không đoán.
- Xong khi: chuyến trong 16 ngày hiện nhiệt độ, chuyến xa hơn hiện nhãn "Tham khảo 3 năm".

### 3. Đánh dấu đã chuyển tiền (backend)
Hiện `Settlement` tính được ai chuyển cho ai nhưng không ghi nhận là đã chuyển.
- Thêm loại `SETTLEMENT` vào `ExpenseType`: `paidBy` = người chuyển, `splitAmong` = đúng một người nhận, khác người chuyển.
- `V6__settlement_expense_type.sql`: nới ràng buộc CHECK của `trip_expenses.expense_type`.
- `Settlement.compute`: cộng cho người chuyển, trừ cho người nhận. Không tính vào tổng thực chi và không tính vào quỹ chung.
- Rà các chỗ đang phân loại theo `ExpenseType` (xuất CSV, tổng chi) để khoản này không bị tính là chi tiêu.
- Test trước: A nợ B 300.000, ghi `SETTLEMENT` 300.000 → không còn ai nợ; chuyển một phần 100.000 → còn nợ 200.000;
  tổng thực chi không đổi; người chuyển trùng người nhận → báo lỗi.

### 5 và 6. Điểm nổi bật
Nguyên nhân kết quả nghèo: Geoapify trả về các điểm **gần trung tâm nhất** (`bias=proximity`), tối đa 40 điểm check-in và 60 quán, trong bán kính 8 km.
Vì vậy quán dồn vào vài con phố, còn điểm nổi tiếng ở xa bị thiếu.
- Claude tạo `backend/src/main/resources/vn-highlights.json`, dạng:
  `[{"destinationKey":"da-lat","spots":[{"name":"...","lat":0,"lon":0,"source":"https://..."}]}]`,
  dùng cùng `key` với `vn-destinations.json`. Mỗi điểm phải có nguồn cho tọa độ.
- Antigravity nạp file, đưa các điểm này lên đầu mục check-in, bỏ trùng với dữ liệu Geoapify theo tên đã bỏ dấu và khoảng cách,
  và loại điểm có tên trùng tên điểm đến. Không ghi điểm nổi bật vào `destination_cache`, để cập nhật file là có hiệu lực ngay.

## Nhắn nhau
Ghi: ngày – ai – nội dung.

- 30/12/2026 – Claude – Workflow sao lưu nay mã hóa file trước khi tải lên. Tùng cần thêm secret `BACKUP_PASSPHRASE`.
- 30/12/2026 – Antigravity – Đã áp `fix-mobile.patch` và `phoi-hop-antigravity.patch` (`.github/workflows/ci.yml`, `.github/workflows/backup-db.yml`, `AGENTS.md`, `docs/VIEC_CAN_LAM.md`) trên nhánh `chore/phoi-hop`, đang kiểm tra và mở PR.
- 30/12/2026 – Antigravity – PR #1 đã merge (việc #1 → Xong). Trên nhánh `chore/ci-destination-cache-it`, cập nhật `.github/workflows/ci.yml` sang `mvn -B test -Dtest='*Test,*IT' -Dapi.version=1.44` vì `mvn -B test` mặc định không chạy `*IT` (log CI cũ chỉ chạy 69 unit test, không có `DestinationCacheIT`).
- 30/12/2026 – Antigravity – Áp `fix-weather.patch` trên nhánh `fix/weather-browser-fallback` (trình duyệt tự lấy bù dự báo Open-Meteo khi backend Render không gọi được Open-Meteo), cập nhật trạng thái việc #2 sang Chờ duyệt.
- 31/12/2026 – Antigravity – PR #3 đã merge (việc #2 → Xong). Áp `fix-hop-thoai-chi-phi.patch` trên nhánh `fix/dialog-cost`.
- 31/12/2026 – Antigravity – Việc #3 (`feat/settlement-backend`): thêm `ExpenseType.SETTLEMENT` (`paidBy` = người chuyển, `splitAmong` = đúng 1 người nhận, khác người chuyển), migration `V6__settlement_expense_type.sql`, loại khỏi tổng thực chi/quỹ chung/CSV `actualSpent`, gắn `tripItemId = null`. Sau khi merge backend, Claude làm việc #4 (`frontend/`). Đồng thời cập nhật lệnh test backend trong `AGENTS.md` và `README.md` thành `mvn clean test "-Dtest=*Test,*IT" -Dapi.version=1.44`.
