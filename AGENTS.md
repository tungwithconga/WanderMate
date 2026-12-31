# Luật chung cho mọi AI làm việc trong repo WanderMate

Hai AI cùng làm: **Antigravity** (chạy trên máy của Tùng) và **Claude** (làm việc qua bản sao của repo).
Việc cần làm và ai nhận nằm ở `docs/VIEC_CAN_LAM.md`. Đọc file đó trước khi bắt đầu.

## Quy trình
1. `git pull` nhánh `main`, chọn **một** việc của mình đang ở trạng thái "Chờ".
2. Tạo nhánh riêng: `fix/...`, `feat/...` hoặc `chore/...`. Không commit thẳng vào `main`.
3. Chỉ sửa file thuộc việc đó. Cần sửa file của bên kia thì ghi vào mục "Nhắn nhau", không tự sửa.
4. Chạy kiểm tra ở dưới, dán kết quả thật vào pull request. Không ghi "đã xong" khi chưa chạy.
5. Tùng duyệt và merge. AI không tự merge, không tự deploy.

## Phân vùng
| Vùng | Bên phụ trách |
|---|---|
| `backend/`, migration, chạy thử trên máy, xem log Render | Antigravity |
| `frontend/`, dữ liệu điểm nổi bật, rà soát pull request | Claude |
| `.github/`, `docs/`, `AGENTS.md` | Bên nào sửa thì báo ở "Nhắn nhau" |

Đổi DTO của backend: merge backend trước, sau đó frontend mới sửa `frontend/src/types/api.ts`.

## Kiểm tra bắt buộc
- Backend: `cd backend && mvn clean test "-Dtest=*Test,*IT" -Dapi.version=1.44` (bật Docker để chạy cả `DestinationCacheIT`)
- Frontend: `cd frontend && npm run lint && npm run build`
- Sửa giao diện: xem lại ở 360px, 480px và 1280px, không được tràn ngang.

## Không được làm
- Không sửa migration đã có (V1–V5). Thay đổi bảng thì thêm file `V6__...sql` trở đi.
- Không commit `.env`, API key, mật khẩu, bản sao database. Repo này công khai.
- Không bịa giá, điểm đánh giá, giờ mở cửa. Thiếu thì hiện "chưa có thông tin"; nội dung AI phải có nhãn "AI gợi ý".
- Không gửi tên thành viên, số tài khoản, ghi chú riêng cho Gemini.
- Không thêm dịch vụ trả phí; backend phải chạy được trong 512 MB RAM.
- Không ping liên tục để giữ Render thức.
- Giao diện và thông báo lỗi viết bằng tiếng Việt.
