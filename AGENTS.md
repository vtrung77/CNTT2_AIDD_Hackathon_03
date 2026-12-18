# Quy ước làm việc với FitSlot

Áp dụng từ gốc `starter-kit/`. Đọc [đặc tả](docs/spec.md) trước khi sửa nghiệp vụ và dùng [kế hoạch](docs/plan.md) để kiểm chứng từng bước. Mã ứng dụng nằm trong `fitslot-booking/`.

## Cấu trúc và trách nhiệm

- **Backend** dùng Java 17, Spring Boot 3.3.5, Spring Data JPA và MySQL. Dùng Gradle Wrapper trong `backend/`. Trong `src/main/java/com/fitslot/`, đặt ánh xạ HTTP ở `controller`, dữ liệu yêu cầu ở `dto`, quy tắc nghiệp vụ ở `service`, truy vấn ở `repository` và ánh xạ bảng ở `model`. Đặt test JUnit 5 trong `src/test/java/com/fitslot/`.
- **Frontend** dùng React 18 và Vite 5. Tập trung lời gọi API và xử lý `data.error` ở `frontend/src/api/bookingsApi.js`. Quản lý trạng thái bộ lọc, thông báo và tải lại danh sách trong `frontend/src/App.jsx`. Gọi đường dẫn tương đối `/api` qua proxy Vite 5173 đến Spring 8080.
- **Tên** viết bằng tiếng Anh. Dùng `PascalCase` cho lớp Java và component React, `camelCase` cho hàm, biến và trường JSON, `UPPER_SNAKE_CASE` cho hằng và enum, `snake_case` cho cột MySQL. Giữ nhãn giao diện tiếng Việt. Tham số `classType` lọc theo `trainer.category`.

## Các quy tắc phải kiểm chứng được

1. Ngày nghiệp vụ `TODAY` đến từ `FITSLOT_TODAY=2026-12-22` trong môi trường hoặc `fitslot-booking/.env`. Chạy backend từ `backend/` để `application.properties` nạp `../.env` và ánh xạ vào `fitslot.today`. Dùng `BookingService.getToday()` cho mọi quyết định và ngày ghi nhận. UI lấy `today` từ `GET /api/health`. Test với một giá trị cấu hình khác để phát hiện ngày viết cứng hoặc phụ thuộc đồng hồ máy.
2. Tái sử dụng `parseStrictDate`, `parseStartTime`, `timesOverlap` và thời lượng `trainer.sessionMinutes`. Kiểm tra lại trên server kể cả khi UI đã khóa nút. Ghi lịch mới và lịch sử trong cùng một giao dịch.
3. Tính tiền bằng VND. Làm tròn từng khoản phí mới đến nghìn đồng gần nhất, phần dư `>= 500` làm tròn lên, `< 500` bỏ đi. Ví dụ `18 499 → 18 000` và `18 500 → 19 000`. Với tỷ lệ nguyên không âm, dùng `((price * (long) percent + 50_000L) / 100_000L) * 1_000L`. Cộng phí sau khi làm tròn. Tính hoàn tiền bằng phép trừ từ giá đã lưu.
4. Trả lỗi JSON `{"error":"..."}` qua `ApiException`, `GlobalExceptionHandler` và `ApiErrorResponse`. Kiểm thử cả HTTP và nội dung JSON. Dùng `400` cho đầu vào sai, `404` cho ID không tồn tại, `409` cho xung đột trạng thái, hạn thao tác, số lần hoặc lịch HLV.
5. Đọc dữ liệu từ MySQL qua repository. Dùng `booking.price` khi tính phí và hoàn tiền. Không hardcode ID, học viên, HLV, giá, ngày hay tổng báo cáo từ `database/init.sql` vào logic hoặc UI. Chỉ dùng các giá trị mẫu làm ví dụ và dữ liệu kiểm thử.

## Kiểm tra trước khi bàn giao

- Giữ nguyên `sample-agent.diff`, chỉ đọc để phản biện trong `submission.md`. Không áp dụng bản vá đó. Không đưa `.env`, mật khẩu, thư mục build hay phụ thuộc cục bộ vào Git. Chia sẻ cấu hình mẫu qua `.env.example`.
- `database/init.sql` có `DROP DATABASE`. Chỉ dùng trên MySQL thử nghiệm có thể xoá dữ liệu, khi backend đã dừng. Không chạy lại để xem lịch sử sau khi khởi động lại.
- Chạy các lệnh PowerShell dưới đây từ gốc repo sau khi cài phụ thuộc. Kiểm tra có test thực sự chạy, build thành công và lệnh cuối không in đường dẫn nào.

```powershell
Push-Location fitslot-booking/backend
try { .\gradlew.bat test } finally { Pop-Location }
npm.cmd --prefix fitslot-booking/frontend run build
git diff --check
git ls-files -- '.env' ':(glob)**/.env'
```
