# WanderMate

Trợ lý du lịch cho nhóm nhỏ (khoảng 10 người): gợi ý **chỗ ở, dịch vụ, quán ăn, điểm check-in**, tự xếp **lịch trình Sáng – Trưa – Chiều – Tối**, cho cả nhóm **lưu mục vào chuyến đi và chia chi phí đầu người**. Chi phí vận hành 0đ trên các gói miễn phí.

| Phần | Công nghệ | Triển khai miễn phí |
|---|---|---|
| Frontend | React 18, Vite, TypeScript, Tailwind CSS, shadcn/ui (Radix), TanStack Query, Axios, react-leaflet + OpenStreetMap | Vercel hoặc Cloudflare Pages |
| Backend | Java 21, Spring Boot 3.3, Spring Data JPA, Validation, Flyway, RestClient | Render (Docker, gói Free 512 MB) |
| Database | PostgreSQL, cache dạng JSONB | Supabase Free |
| Dữ liệu | Geoapify Places (OpenStreetMap), Open-Meteo, Gemini, Unsplash (tùy chọn) | gói miễn phí, không cần thẻ trừ khi ghi chú |

Thiếu key nào thì phần đó chạy **dữ liệu demo** (mẫu Đà Lạt) hoặc **lịch trình theo quy tắc**; ứng dụng không dừng.

---

## 1. Kiến trúc

```
React (Vercel) ──HTTPS──> Spring Boot (Render) ──> PostgreSQL (Supabase)
                                   │
                                   ├─> Geoapify Geocoding + Places   (cache 14 ngày trong destination_cache, JSONB)
                                   ├─> Open-Meteo                    (cache 3 giờ trong bộ nhớ)
                                   ├─> Gemini generateContent        (cache 14 ngày trong itinerary_cache)
                                   └─> Unsplash (ảnh bìa, tùy chọn)
```

**Cache-Aside (DestinationService):**

1. Tên điểm đến được chuẩn hóa (`Đà Lạt`, `da lat`, `DaLat` → `dalat`) và tra bảng `geocode_alias`; chưa có mới gọi Geoapify Geocoding một lần.
2. Đọc `destination_cache` theo `place_id`. Còn hạn 14 ngày → trả ngay, header `X-Cache: HIT`.
3. Hết hạn hoặc chưa có → gọi song song 5 nhóm Places (virtual threads), lưu đè, trả `X-Cache: MISS`. Hai người tìm cùng lúc chỉ gọi API một lần.
4. API ngoài lỗi mà còn bản cũ → trả bản cũ kèm cảnh báo (`X-Cache: STALE`). Nhóm nào lỗi thì kết quả không được lưu, lần sau thử lại.
5. Đổi ngày, số người, ngân sách, phong cách **không** tốn thêm lượt Geoapify: dữ liệu thô được lọc lại trong bộ nhớ.
6. Đếm credits Geoapify trong ngày; gần 3.000 thì chỉ phục vụ từ cache.

**Lịch trình:** backend tự gom điểm gần nhau theo ngày (k-means trên tọa độ, sắp thứ tự láng giềng gần nhất, gán quán ăn gần cụm). Gemini chỉ sắp xếp lại bản nháp và viết mô tả, trả JSON theo schema (structured output). Backend loại mọi `placeId` không có trong dữ liệu, bù ngày bị thiếu, lỗi hoặc hết quota (HTTP 429) thì dùng lịch trình theo quy tắc. Golden hour tính từ giờ mặt trời mọc/lặn của Open-Meteo, ngày ngoài 16 ngày dự báo thì tính theo thiên văn (ghi "ước tính").

**Quy tắc trung thực dữ liệu:** Geoapify (OpenStreetMap) không có điểm đánh giá, giá hay ảnh quán, nên các trường đó không bao giờ được bịa. Giá phòng là khoảng tham khảo theo mức ngân sách (ghi rõ), kèm link Booking/Agoda đã điền ngày. Món nên thử và giá mỗi người do AI ước tính đều có nhãn **"AI gợi ý"**. Thiếu dữ liệu thì hiện "chưa có thông tin".

**Chuyến đi nhóm (không cần tài khoản):** tạo chuyến nhận `shareToken` (32 ký tự, ai có link thì xem) và **mã sửa 6 số** (chỉ hiện một lần, server lưu hash BCrypt). Sửa cần header `X-Edit-Code`; sai 10 lần trong 15 phút bị chặn tạm. Hai người sửa cùng lúc: khóa lạc quan `@Version`, người sau nhận 409 và tự tải lại. Chuyến không ai mở 180 ngày tự bị xóa.

## 2. Cấu trúc thư mục

```
backend/src/main/java/com/travelplanner/
├── config/        AppProperties, AppConfig (chọn client thật/demo, CORS), ConfigController
├── common/        xử lý lỗi tập trung (ProblemDetail tiếng Việt), Texts, Geo
├── destination/
│   ├── client/    GeoapifyGeocodingClient, GeoapifyPlacesClient, OpenMeteoClient, UnsplashClient, DemoClients, CreditMeter
│   ├── dto/  entity/  repository/
│   ├── service/   DestinationService (cache-aside), DestinationCacheStore, SuggestService, PriceRules,
│   │              BookingLinks, WeatherService, SunCalculator, GoldenHourCalculator
│   └── controller/DestinationController
├── itinerary/     ItineraryClusterer, RuleBasedItinerary, GeminiItineraryService, CostEstimator, ItineraryService
├── trip/          Trip, TripItem, TripService, CostCalculator, EditCodeGuard, TripExporter (.ics, .csv),
│                  TripController, SharePageController (/s/{token}: thẻ Open Graph)
└── ops/           RateLimitFilter, PingController (/api/health, /api/ping)
backend/src/main/resources/db/migration/   V1__init.sql, V2__itinerary_cache.sql

frontend/src/
├── pages/         SearchPage, ResultsPage (5 tab), TripPage, MyTripsPage
├── components/    SearchForm, PlaceCardView, OverviewTab, ListsTabs, MapTab, TripCart (drawer chi phí), WeatherStrip…
│   └── ui/        button, card, badge, input, tabs, sheet (kiểu shadcn/ui)
├── hooks/         useServerWake, useSearchCriteria (zod), useTrip, useMediaQuery
├── services/      http (axios), api
├── types/         api.ts (khớp DTO backend)
└── lib/           format, labels, storage (localStorage bọc try/catch)
```

## 3. API

| Phương thức | Đường dẫn | Ghi chú |
|---|---|---|
| GET | `/api/destinations/search?q=Đà Lạt` | Tóm tắt điểm đến; header `X-Cache` |
| POST | `/api/destinations/{key}/suggest` | `checkIn, checkOut, people, budgetLevel (TIET_KIEM, TRUNG_BINH, CAO_CAP), styles[] (NGHI_DUONG, KHAM_PHA, AM_THUC, SAN_MAY)` |
| POST | `/api/destinations/{key}/itinerary` | Như trên + `regenerate` |
| POST | `/api/trips` | Tạo chuyến, trả `shareToken`, `editCode` |
| GET | `/api/trips/{token}` | Xem; gửi `X-Edit-Code` để biết có quyền sửa |
| POST | `/api/trips/{token}/verify` | 204 nếu mã đúng |
| PATCH / DELETE | `/api/trips/{token}` | Đổi tên, số người / xóa chuyến |
| POST | `/api/trips/{token}/items` | Thêm mục |
| PATCH / DELETE | `/api/trips/{token}/items/{id}` | Sửa ngày, buổi, giá, số lượng / xóa |
| POST | `/api/trips/{token}/apply-itinerary` | Đưa cả lịch trình vào chuyến |
| GET | `/api/trips/{token}/export.ics`, `export.csv` | File lịch, bảng chi phí (UTF-8 có BOM cho Excel) |
| POST | `/api/taste/chat` | Hỏi gu du lịch: gửi các câu đã trả lời, nhận câu hỏi tiếp hoặc hồ sơ gu |
| POST | `/api/tiktok/resolve` | Đọc mô tả video TikTok, trả các địa điểm khớp dữ liệu bản đồ |
| GET | `/api/trips/{token}/group` | Thành viên, khoản chi, ai nợ ai, lượt thích, đồ cần mang |
| POST / DELETE | `/api/trips/{token}/group/members[/{id}]` | Thêm / xóa thành viên |
| POST / DELETE | `/api/trips/{token}/group/expenses[/{id}]` | Ghi / xóa khoản chi |
| POST | `/api/trips/{token}/group/votes/{itemId}` | Thích hoặc bỏ thích một mục |
| POST / PATCH / DELETE | `/api/trips/{token}/group/checklist[/{id}]` | Đồ cần mang; `POST …/checklist/suggest` để gợi ý |
| GET | `/s/{token}` | Trang chia sẻ có thẻ Open Graph, chuyển sang frontend |
| GET | `/api/health`, `/api/ping`, `/api/config` | Kiểm tra máy chủ; ping chạm database; cấu hình đang dùng |

## 4. Chạy ở máy mình

Cần JDK 21, Maven 3.9+, Node 20+, Docker (cho PostgreSQL).

```bash
cp .env.example .env              # điền key nếu có
docker compose up -d db           # PostgreSQL ở cổng 5432

cd backend
export $(grep -v '^#' ../.env | xargs)    # Windows: đặt biến môi trường thủ công
mvn spring-boot:run               # Flyway tự tạo bảng

cd ../frontend
npm install
npm run dev                       # http://localhost:5173
```

Chạy cả bộ bằng Docker (giới hạn 512 MB như Render): `docker compose --profile full up --build` → http://localhost:3000.

Kiểm tra: `cd backend && mvn clean test "-Dtest=*Test,*IT" -Dapi.version=1.44` (test tích hợp `DestinationCacheIT` cần Docker, không có thì tự bỏ qua); `cd frontend && npm run lint && npm run build`.

## 5. Triển khai miễn phí

**Lấy key**
- Geoapify: đăng ký tại myprojects.geoapify.com, tạo project, lấy API key. Gói Free 3.000 credits/ngày, phải hiện "Powered by Geoapify" (đã có ở chân trang và bản đồ).
- Gemini: tạo key trong Google AI Studio; đặt `GEMINI_MODEL` là tên một model "flash" đang có trong AI Studio (tên model đổi theo thời gian nên không ghi cứng). Lưu ý: ở gói miễn phí, dữ liệu gửi lên có thể được Google dùng để cải thiện sản phẩm.
- Unsplash (tùy chọn): tạo app tại unsplash.com/developers.

**Supabase**
1. Tạo project. Vào **Connect**, chọn **Session pooler** (hỗ trợ IPv4). Không dùng "Direct connection" vì chỉ có IPv6, Render không kết nối được.
2. Đổi chuỗi sang JDBC: `jdbc:postgresql://<host>.pooler.supabase.com:5432/postgres?sslmode=require`, user dạng `postgres.<project-ref>`.

**Render**
1. Đưa code lên GitHub. Render → New → **Blueprint** → chọn repo (dùng `render.yaml`).
2. Điền `DB_URL`, `DB_USER`, `DB_PASSWORD`, các key, `APP_CORS_ORIGINS` và `APP_FRONTEND_URL` (domain Vercel).

**Vercel**
1. Import repo, Root Directory = `frontend`, framework Vite.
2. Biến `VITE_API_URL` = URL Render (ví dụ `https://wandermate-api.onrender.com`). `vercel.json` đã chuyển mọi đường dẫn về `index.html`.

**GitHub Actions** (Settings → Secrets → Actions)
- `BACKEND_URL`: URL Render. Workflow `keep-supabase-awake` gọi `/api/ping` 3 ngày/lần để Supabase không tự tạm dừng.
- `SUPABASE_DB_URL`: chuỗi Session pooler dạng `postgresql://...`. Workflow `backup-db` chạy `pg_dump` hằng tuần, giữ bản sao 28 ngày trong mục Artifacts của repo.

## 6. Giới hạn cần biết

- Không hiện số sao Google: Places API tính phí theo lượt. Nhãn "Nổi bật" lấy từ Wikidata (dữ liệu mở), nút "Xem đánh giá" mở Google Maps để người dùng tự xem.
- TikTok: chỉ đọc phần mô tả công khai qua oEmbed, không tải video. Link rút gọn `vt.tiktok.com` có thể không đọc được, nên dùng link đầy đủ.
- Hạn mức AI mới: `app.rate-limit.ai-calls-per-day` (mặc định 60 lượt mỗi IP mỗi ngày).

- **Render Free** tự tắt sau 15 phút không có request; lần mở đầu chờ khoảng 1 phút (app hiện màn hình "Đang đánh thức máy chủ"). Không nên ping liên tục để giữ máy thức.
- **Supabase Free** tạm dừng project khi ít hoạt động 7 ngày (đã có workflow ping) và không có backup tự động (đã có workflow sao lưu).
- **Geoapify** 3.000 credits/ngày; mỗi điểm đến mới tốn khoảng 10 credits, sau đó dùng cache 14 ngày. Mức tính credits trong `CreditMeter` là ước tính, đối chiếu trang Pricing Details của Geoapify.
- **Dữ liệu OpenStreetMap ở Việt Nam** thường thiếu giờ mở cửa, website; không có điểm đánh giá, giá, ảnh. Thứ hạng quán dựa trên độ đầy đủ thông tin và khoảng cách, không phải số sao.
- **Giá phòng** không có API miễn phí (Amadeus Self-Service đã đóng 17/7/2026, Hotellook đã đóng); chỉ có khoảng tham khảo + link Booking/Agoda.
- **Open-Meteo** miễn phí cho mục đích phi thương mại, dự báo tối đa 16 ngày.
- Rate limit theo IP: 30 request/phút cho tra cứu, 20 lịch trình/ngày (chỉnh trong `application.yml`).
- Lệnh đo RAM thật: `docker compose --profile full up --build`, sau đó `docker stats` khi đang tạo lịch trình.

## 7. Thay đổi so với bản Travel Planner

- Google Places → Geoapify; Claude → Gemini; H2 → PostgreSQL + Flyway; cache trong bộ nhớ → bảng JSONB.
- Bảng `saved_trip` và cơ chế `X-Client-Id` bị bỏ, thay bằng chuyến đi chia sẻ qua link + mã sửa. Dữ liệu chuyến cũ (nếu có) không được chuyển sang.
- Frontend viết lại bằng TypeScript + Tailwind + shadcn/ui, giữ bảng màu cũ.
- Chọn ngày dùng ô `date` của trình duyệt thay cho Calendar của shadcn để bớt một thư viện.
