# Kế hoạch triển khai FitSlot

Thực hiện theo [đặc tả](spec.md). Các lệnh dưới đây là kịch bản kiểm chứng sau khi triển khai. Chạy PowerShell từ `starter-kit/`. Cần JDK 17, Node.js, npm và MySQL thử nghiệm. Cấu hình kết nối trong `fitslot-booking/.env` theo `.env.example` và đặt `FITSLOT_TODAY=2026-12-22`.

Dùng dữ liệu mẫu độc lập cho mỗi bước 4.1, 4.2 và 4.3 để các lệnh ghi không làm sai kết quả của bước sau. Ưu tiên bản sao MySQL thử nghiệm. `database/init.sql` xoá cả `fitslot_db`, chỉ nạp vào môi trường có thể xoá và khi backend đã dừng.

Khởi động backend và frontend trong hai cửa sổ riêng. Kiểm tra UI tại `http://localhost:5173`.

```powershell
# Cửa sổ 1
Set-Location fitslot-booking/backend
.\gradlew.bat bootRun
```

```powershell
# Cửa sổ 2
Set-Location fitslot-booking/frontend
npm.cmd ci
npm.cmd run dev
```

Trong cửa sổ 3, chạy đoạn dùng chung dưới đây một lần. Hàm gửi JSON in cả mã HTTP và phản hồi để kiểm tra ca lỗi.

```powershell
$api = 'http://localhost:8080/api'
$bookings = "$api/bookings"
function Send-FitSlotRequest([string]$Path, [hashtable]$Body) {
    $Body | ConvertTo-Json -Compress |
        curl.exe -sS -i -H 'Content-Type: application/json' --data-binary '@-' "$bookings/$Path"
}
Invoke-RestMethod "$api/health"
```

## Bước 1 · 4.1 Danh sách và check-in

Sửa thứ tự truy vấn trong `BookingRepository`. Nối bộ lọc `classType` qua controller, service và UI. Thêm check-in, thông báo lỗi và tải lại danh sách. Viết test cho hai buổi trùng ngày giờ, bộ lọc kết hợp và ngày cấu hình khác.

```powershell
(Invoke-RestMethod $bookings).bookings.id -join ','
(Invoke-RestMethod "${bookings}?classType=YOGA&status=BOOKED").bookings.id -join ','
curl.exe -sS -i "${bookings}?classType=PILATES"
curl.exe -sS -i -X POST "$bookings/1/check-in"
curl.exe -sS -i -X POST "$bookings/1/check-in"
curl.exe -sS -i -X POST "$bookings/2/check-in"
curl.exe -sS -i -X POST "$bookings/99999/check-in"
```

**Đạt khi** ngày hệ thống là 22/12/2026, danh sách bắt đầu bằng `18,17,16`, bộ lọc trả `1,8,9,21`, loại sai trả 400. Bốn lệnh check-in lần lượt trả 200, 409, 409, 404. #1 chuyển thành `CHECKED_IN` và biến mất khỏi bộ lọc `BOOKED`. Các lỗi đều có `{"error":"..."}`.

## Bước 2 · 4.2 Đổi lịch và lưu lịch sử

Tái sử dụng kiểm tra lịch của `BookingService`, loại chính buổi đang đổi khỏi truy vấn trùng giờ. Thêm bảng và repository lịch sử MySQL, ghi chung giao dịch với buổi. Làm form đổi lịch và màn hình xem phí, lịch sử. Viết test cả lỗi ghi lịch sử để xác nhận giao dịch được hoàn tác.

```powershell
Send-FitSlotRequest '8/reschedule' @{newDate='2026-12-26'; newStartTime='11:30'}
Send-FitSlotRequest '8/reschedule' @{newDate='2026-12-27'; newStartTime='12:00'}
Send-FitSlotRequest '8/reschedule' @{newDate='2026-12-28'; newStartTime='17:00'}
Send-FitSlotRequest '4/reschedule' @{newDate='2026-12-26'; newStartTime='18:00'}
Send-FitSlotRequest '4/reschedule' @{newDate='2026-12-26'; newStartTime='18:30'}
Send-FitSlotRequest '7/reschedule' @{newDate='2026-12-26'; newStartTime='18:00'}
Send-FitSlotRequest '2/reschedule' @{newDate='2027-01-01'; newStartTime='12:00'}
Send-FitSlotRequest '2/reschedule' @{newDate='2026-12-25'; newStartTime='09:15'}
Send-FitSlotRequest '1/reschedule' @{newDate='2026-12-23'; newStartTime='09:00'}
curl.exe -sS -i "$bookings/8"
```

**Đạt khi** #8 thu 19 000 rồi 37 000 đồng, lần ba trả 409. Khởi động lại riêng backend, gọi lại lệnh cuối và xác nhận hai dòng lịch sử vẫn còn, tổng phí 56 000 đồng. #4 trùng giờ trả 409 rồi nối tiếp thành công với phí 66 000 đồng. #7 dùng được chỗ đã huỷ với phí 53 000 đồng. Hai lần thử #2 trả 400, #1 trả 409. Các lần bị từ chối không làm tăng phí, số lượt hay số dòng lịch sử.

## Bước 3 · 4.3 Huỷ và báo cáo tháng

Triển khai tính phạt, hoàn tiền và lưu bên huỷ, ngày huỷ. Thêm truy vấn theo tháng tập và nhóm theo loại lớp. Nối UI huỷ và bảng báo cáo. Viết test cho các mốc ngày, phí đổi đã tích luỹ và [quyết định về học viên vắng mặt](spec.md#quyết-định-về-học-viên-vắng-mặt).

```powershell
$report = "$api/reports/monthly"
curl.exe -sS -i "${report}?month=2026-12"
Send-FitSlotRequest '14/cancel' @{cancelledBy='MEMBER'}
curl.exe -sS -i "${report}?month=2026-12"
Send-FitSlotRequest '14/cancel' @{cancelledBy='MEMBER'}
Send-FitSlotRequest '4/cancel' @{cancelledBy='MEMBER'}
Send-FitSlotRequest '2/cancel' @{cancelledBy='MEMBER'}
Send-FitSlotRequest '1/cancel' @{cancelledBy='MEMBER'}
Send-FitSlotRequest '8/cancel' @{cancelledBy='MEMBER'}
Send-FitSlotRequest '9/cancel' @{cancelledBy='GYM'}
Send-FitSlotRequest '7/cancel' @{cancelledBy='OTHER'}
Send-FitSlotRequest '11/cancel' @{cancelledBy='MEMBER'}
curl.exe -sS -i "${report}?month=2027-01"
curl.exe -sS -i "${report}?month=2026-13"
```

**Đạt khi** báo cáo gốc có đủ ba loại với tổng 1 040 000 đồng. Sau khi MEMBER huỷ #14, chỉ BOXING tăng 250 000 đồng, hoàn 0 đồng, ngày huỷ 22/12/2026. Huỷ lần hai trả 409. Số tiền hoàn cho #4, #2, #1, #8, #9 lần lượt là 154 000, 175 000, 92 000, 185 000, 195 000 đồng. Bên huỷ sai trả 400, buổi đã check-in trả 409. Tháng trống đủ ba dòng bằng 0, tháng 13 trả 400.

## Bước 4 · Kiểm thử hồi quy và submission

Chạy lại test backend, build frontend và thử trên UI cả luồng đặt buổi sẵn có. Ghi lệnh, đầu vào, mã HTTP và kết quả chạy thật vào `submission.md` mục 2–4. Mục 1 dẫn tới ba tài liệu và quyết định vắng mặt ở mục 4.3. Mục 5 nêu ít nhất ba lỗi trong `sample-agent.diff`, hậu quả có ví dụ và cách sửa. Giữ nguyên file mẫu.

```powershell
java -version
node --version
Push-Location fitslot-booking/backend
try { .\gradlew.bat clean test } finally { Pop-Location }
npm.cmd --prefix fitslot-booking/frontend run build
$first = git rev-list --max-parents=0 HEAD
git log --oneline
git diff --stat $first HEAD
git diff --exit-code $first -- sample-agent.diff
git diff --check $first HEAD
git ls-files -- '.env' ':(glob)**/.env'
git status
```

**Đạt khi** có test cho cả ba nhóm nghiệp vụ và tất cả đều qua, Vite build thành công, bản diff mẫu không đổi, Git không theo dõi `.env`. Đưa kết quả Git, build và nhận xét phạm vi sửa vào mục 6 của phiếu. Sau khi lưu và commit phiếu, kiểm tra lại `git status` để bảo đảm cây làm việc sạch.
