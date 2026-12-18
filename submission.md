# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 03
- **Họ và tên:** Nguyễn Việt Trung
- **Lớp:** CNTT2
- **Link repository GitHub:** https://github.com/vtrung77/CNTT2_AIDD_Hackathon_03
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** OpenJDK 17.0.19 (Temurin-17.0.19+10), Node.js v24.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp học viên vắng mặt (mục 4.3):

```text
- Quy ước dự án: AGENTS.md
- Đặc tả nghiệp vụ: docs/spec.md
- Kế hoạch triển khai và kiểm chứng: docs/plan.md
- Quyết định trường hợp học viên vắng mặt (mục 4.3): docs/spec.md, mục "## 4.3 Huỷ buổi và báo cáo tháng" -> "### Quyết định về học viên vắng mặt" (dòng 80-88).
  Tóm tắt: Cho phép huỷ thủ công buổi BOOKED quá hạn (sessionDate < TODAY). Nếu MEMBER huỷ thì thu 100% giá gốc (cancelFee = price, refundAmount = 0, giữ nguyên rescheduleFee); nếu GYM huỷ thì miễn phạt (cancelFee = 0) và hoàn toàn bộ price + rescheduleFee. Cả hai trường hợp đều chuyển status = CANCELLED và ghi cancelled_date = TODAY.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo loại lớp, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự danh sách sau khi sửa, lọc loại lớp, loại sai, check-in đúng ngày, check-in khác ngày, check-in buổi không tồn tại).

```shell
# Nạp lại CSDL mẫu từ fitslot-booking/database/init.sql và khởi chạy Backend (cổng 8080)
# 1. Kiểm tra /api/health
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/health"

# 2. Kiểm tra thứ tự danh sách tất cả buổi tập (sessionDate ASC, startTime ASC, id ASC)
curl -s "http://localhost:8080/api/bookings"

# 3. Lọc đồng thời classType=YOGA và status=BOOKED
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/bookings?classType=YOGA&status=BOOKED"

# 4. Lọc classType sai (phân biệt hoa thường -> 400)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/bookings?classType=yoga"

# 5. Check-in thành công buổi hôm nay (#3, 2026-12-22, BOOKED)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/3/check-in"

# 6. Check-in lại buổi #3 đã CHECKED_IN (409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/3/check-in"

# 7. Check-in buổi tương lai #2 (2026-12-24 -> 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/2/check-in"

# 8. Check-in buổi quá hạn #14 (2026-12-19 -> 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/14/check-in"

# 9. Check-in buổi đã huỷ #6 (CANCELLED -> 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/6/check-in"

# 10. Check-in ID không tồn tại #999 (404)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/999/check-in"
```

```text
# 1. /api/health
{"today":"2026-12-22","ok":true}
HTTP_STATUS:200

# 2. Thứ tự 22 buổi từ GET /api/bookings (3 ID đầu: 18, 17, 16; ngày 2026-12-24 có #10 06:30 trước #2 18:00)
Count: 22
#18 2026-11-12 08:00 YOGA CHECKED_IN
#17 2026-11-20 18:00 FITNESS CANCELLED
#16 2026-11-28 09:00 BOXING CHECKED_IN
#22 2026-12-05 19:30 FITNESS CHECKED_IN
#20 2026-12-10 06:30 FITNESS CANCELLED
#13 2026-12-15 07:00 YOGA CHECKED_IN
#15 2026-12-18 12:00 FITNESS CHECKED_IN
#14 2026-12-19 19:00 BOXING BOOKED
#11 2026-12-21 17:00 FITNESS CHECKED_IN
#1 2026-12-22 07:00 YOGA BOOKED
#3 2026-12-22 18:00 FITNESS BOOKED
#12 2026-12-23 06:00 YOGA CANCELLED
#4 2026-12-23 09:00 BOXING BOOKED
#10 2026-12-24 06:30 BOXING BOOKED
#2 2026-12-24 18:00 BOXING BOOKED
#8 2026-12-25 19:00 YOGA BOOKED
#5 2026-12-26 17:00 BOXING BOOKED
#6 2026-12-26 18:00 FITNESS CANCELLED
#9 2026-12-27 08:00 YOGA BOOKED
#7 2026-12-28 07:00 FITNESS BOOKED
#19 2026-12-29 20:00 BOXING BOOKED
#21 2026-12-30 12:00 YOGA BOOKED

# 3. GET /api/bookings?classType=YOGA&status=BOOKED (đúng chuỗi ID: 1, 8, 9, 21)
{"bookings":[{"id":1,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Nguyen Minh Anh","sessionDate":"2026-12-22","startTime":"07:00","price":185000,"status":"BOOKED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"08:00"},{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-25","startTime":"19:00","price":185000,"status":"BOOKED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"20:00"},{"id":9,"trainer":{"id":2,"name":"Le Minh Chau","category":"YOGA","sessionPrice":150000,"sessionMinutes":90},"memberName":"Dang Quang Vinh","sessionDate":"2026-12-27","startTime":"08:00","price":150000,"status":"BOOKED","rescheduleCount":2,"rescheduleFee":45000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"09:30"},{"id":21,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Chu Thanh Tam","sessionDate":"2026-12-30","startTime":"12:00","price":185000,"status":"BOOKED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"13:00"}]}
HTTP_STATUS:200

# 4. GET /api/bookings?classType=yoga
{"error":"Invalid classType filter"}
HTTP_STATUS:400

# 5. POST /api/bookings/3/check-in
{"booking":{"id":3,"trainer":{"id":5,"name":"Hoang Gia Bao","category":"FITNESS","sessionPrice":300000,"sessionMinutes":60},"memberName":"Le Thu Hang","sessionDate":"2026-12-22","startTime":"18:00","price":300000,"status":"CHECKED_IN","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"19:00"}}
HTTP_STATUS:200

# 6. POST /api/bookings/3/check-in (gọi lại)
{"error":"Only BOOKED sessions can be updated"}
HTTP_STATUS:409

# 7. POST /api/bookings/2/check-in (tương lai)
{"error":"Check-in is only allowed on the session date"}
HTTP_STATUS:409

# 8. POST /api/bookings/14/check-in (quá hạn)
{"error":"Check-in is only allowed on the session date"}
HTTP_STATUS:409

# 9. POST /api/bookings/6/check-in (CANCELLED)
{"error":"Only BOOKED sessions can be updated"}
HTTP_STATUS:409

# 10. POST /api/bookings/999/check-in (không tồn tại)
{"error":"Booking not found"}
HTTP_STATUS:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi lịch và lịch sử)

Ghi các ca: đổi sang từng khung giờ (có ca làm tròn phí), trùng giờ HLV, buổi nối tiếp đúng giờ kết thúc, đổi lần 3, ngày hoặc giờ mới sai, buổi hôm nay, xem lịch sử.

```shell
# 1. Đổi #8 sang 2026-12-26 07:00 (< 12:00 -> 10% của 185000 = 18500 làm tròn lên 19000)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-26","newStartTime":"07:00"}' "http://localhost:8080/api/bookings/8/reschedule"

# 2. Đổi #8 lần 2 sang 2026-12-27 12:00 (12:00-16:59 -> 20% = 37000, tổng phí = 56000)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-27","newStartTime":"12:00"}' "http://localhost:8080/api/bookings/8/reschedule"

# 3. Đổi #8 lần 3 (quá 2 lần -> 409) và đổi #9 (đã có rescheduleCount=2 -> 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"17:00"}' "http://localhost:8080/api/bookings/8/reschedule"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-28","newStartTime":"10:00"}' "http://localhost:8080/api/bookings/9/reschedule"

# 4. Đổi #4 sang 2026-12-26 18:00 (trùng HLV #4 với buổi #5 17:00-18:30 -> 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-26","newStartTime":"18:00"}' "http://localhost:8080/api/bookings/4/reschedule"

# 5. Đổi #4 sang 2026-12-26 18:30 (nối tiếp đúng giờ kết thúc #5; >= 17:00 -> 30% của 220000 = 66000 -> 200)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-26","newStartTime":"18:30"}' "http://localhost:8080/api/bookings/4/reschedule"

# 6. Đổi buổi hôm nay #1 (409) và buổi đã CHECKED_IN #11 (409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-23","newStartTime":"09:00"}' "http://localhost:8080/api/bookings/1/reschedule"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-23","newStartTime":"09:00"}' "http://localhost:8080/api/bookings/11/reschedule"

# 7. Ngày/giờ mới sai trên #7 (ngày = TODAY, phút = 15, kết thúc sau 22:00 -> 400)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-22","newStartTime":"09:00"}' "http://localhost:8080/api/bookings/7/reschedule"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-29","newStartTime":"09:15"}' "http://localhost:8080/api/bookings/7/reschedule"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-29","newStartTime":"21:30"}' "http://localhost:8080/api/bookings/7/reschedule"

# 8. Xem lại chi tiết và lịch sử đổi lịch từ API & kiểm chứng trực tiếp bảng reschedule_logs trong MySQL
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/bookings/8"
mysql -u root -D fitslot_db -e "SELECT id, booking_id, old_date, old_start_time, new_date, new_start_time, fee, created_at FROM reschedule_logs ORDER BY id;"
```

```text
# 1. Đổi #8 sang 2026-12-26 07:00 (10% làm tròn lên 19000)
{"booking":{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-26","startTime":"07:00","price":185000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":19000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"08:00"},"history":[{"id":1,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"createdAt":"2026-12-22","bookingId":8}],"fee":19000}
HTTP_STATUS:200

# 2. Đổi #8 lần 2 sang 2026-12-27 12:00 (20% = 37000, tổng 56000)
{"booking":{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-27","startTime":"12:00","price":185000,"status":"BOOKED","rescheduleCount":2,"rescheduleFee":56000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"13:00"},"history":[{"id":1,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"createdAt":"2026-12-22","bookingId":8},{"id":2,"oldDate":"2026-12-26","oldStartTime":"07:00","newDate":"2026-12-27","newStartTime":"12:00","fee":37000,"createdAt":"2026-12-22","bookingId":8}],"fee":37000}
HTTP_STATUS:200

# 3. Đổi #8 lần 3 & #9 (quá 2 lần)
{"error":"Maximum of two reschedules reached"}
HTTP_STATUS:409
{"error":"Maximum of two reschedules reached"}
HTTP_STATUS:409

# 4. Đổi #4 trùng giờ HLV với #5 (18:00)
{"error":"The trainer already has a session at this time"}
HTTP_STATUS:409

# 5. Đổi #4 nối tiếp đúng giờ kết thúc #5 (18:30, phí 30% = 66000)
{"booking":{"id":4,"trainer":{"id":4,"name":"Vo Thanh Tung","category":"BOXING","sessionPrice":220000,"sessionMinutes":90},"memberName":"Pham Gia Huy","sessionDate":"2026-12-26","startTime":"18:30","price":220000,"status":"BOOKED","rescheduleCount":1,"rescheduleFee":66000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"20:00"},"history":[{"id":3,"oldDate":"2026-12-23","oldStartTime":"09:00","newDate":"2026-12-26","newStartTime":"18:30","fee":66000,"createdAt":"2026-12-22","bookingId":4}],"fee":66000}
HTTP_STATUS:200

# 6. Đổi buổi hôm nay #1 & buổi CHECKED_IN #11
{"error":"Reschedule at least one day before the session"}
HTTP_STATUS:409
{"error":"Only BOOKED sessions can be updated"}
HTTP_STATUS:409

# 7. Ngày/giờ mới sai trên #7
{"error":"Choose a future date within 7 days after the current session"}
HTTP_STATUS:400
{"error":"newStartTime must start on the hour or half hour"}
HTTP_STATUS:400
{"error":"The session must start at 06:00 or later and end by 22:00"}
HTTP_STATUS:400

# 8. GET /api/bookings/8 và kiểm chứng bảng reschedule_logs trong MySQL
{"booking":{"id":8,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Bui Thanh Mai","sessionDate":"2026-12-27","startTime":"12:00","price":185000,"status":"BOOKED","rescheduleCount":2,"rescheduleFee":56000,"cancelFee":0,"refundAmount":0,"cancelledBy":null,"cancelledDate":null,"endTime":"13:00"},"history":[{"id":1,"oldDate":"2026-12-25","oldStartTime":"19:00","newDate":"2026-12-26","newStartTime":"07:00","fee":19000,"createdAt":"2026-12-22","bookingId":8},{"id":2,"oldDate":"2026-12-26","oldStartTime":"07:00","newDate":"2026-12-27","newStartTime":"12:00","fee":37000,"createdAt":"2026-12-22","bookingId":8}]}
HTTP_STATUS:200

id	booking_id	old_date	old_start_time	new_date	new_start_time	fee	created_at
1	8	2026-12-25	19:00:00.000000	2026-12-26	07:00:00.000000	19000	2026-12-22
2	8	2026-12-26	07:00:00.000000	2026-12-27	12:00:00.000000	37000	2026-12-22
3	4	2026-12-23	09:00:00.000000	2026-12-26	18:30:00.000000	66000	2026-12-22
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ buổi và báo cáo)

Ghi các ca: MEMBER huỷ báo trước 1–2 ngày, huỷ đúng ngày tập, báo trước từ 3 ngày, GYM huỷ buổi đã đổi lịch, bên huỷ sai, huỷ buổi đã check-in, học viên vắng mặt (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
# 0. Báo cáo tháng gốc trên dữ liệu init.sql (trước khi thao tác)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/reports/monthly?month=2026-11"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/reports/monthly?month=2026-12"

# 1. MEMBER huỷ báo trước >= 3 ngày (#7, 2026-12-28, d=6 -> 0%, hoàn 175000)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"MEMBER"}' "http://localhost:8080/api/bookings/7/cancel"

# 2. MEMBER huỷ báo trước 1-2 ngày (#2, 2026-12-24, d=2 -> 30% = 75000, hoàn 175000)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"MEMBER"}' "http://localhost:8080/api/bookings/2/cancel"

# 3. MEMBER huỷ đúng ngày tập (#1, 2026-12-22, d=0 -> 50% của 185000 = 92500 làm tròn lên 93000, hoàn 92000)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"MEMBER"}' "http://localhost:8080/api/bookings/1/cancel"

# 4. GYM huỷ buổi đã đổi lịch (#9, price=150000, rescheduleFee=45000 -> phạt 0, hoàn 195000)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"GYM"}' "http://localhost:8080/api/bookings/9/cancel"

# 5. Học viên vắng mặt theo quy tắc tự quyết (#14, 2026-12-19, d=-3, MEMBER huỷ -> phạt 250000, hoàn 0)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"MEMBER"}' "http://localhost:8080/api/bookings/14/cancel"

# 6. Bên huỷ sai (ADMIN -> 400) & huỷ buổi đã CHECKED_IN (#11 -> 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"ADMIN"}' "http://localhost:8080/api/bookings/19/cancel"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"cancelledBy":"MEMBER"}' "http://localhost:8080/api/bookings/11/cancel"

# 7. Check-in và đổi lịch sau khi buổi #2 đã CANCELLED (đều trả 409)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST "http://localhost:8080/api/bookings/2/check-in"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X POST -H "Content-Type: application/json" -d '{"newDate":"2026-12-25","newStartTime":"10:00"}' "http://localhost:8080/api/bookings/2/reschedule"

# 8. Báo cáo tháng 2026-11, 2026-12 sau các thao tác và tháng sai 2026-13 (400)
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/reports/monthly?month=2026-11"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/reports/monthly?month=2026-12"
curl -s -w "\nHTTP_STATUS:%{http_code}\n" -X GET "http://localhost:8080/api/reports/monthly?month=2026-13"
```

```text
# 0. Báo cáo tháng gốc (init.sql)
{"report":[{"classType":"YOGA","checkedInCount":1,"cancelledCount":0,"revenue":150000},{"classType":"BOXING","checkedInCount":1,"cancelledCount":0,"revenue":220000},{"classType":"FITNESS","checkedInCount":0,"cancelledCount":1,"revenue":150000}],"month":"2026-11"}
HTTP_STATUS:200
{"report":[{"classType":"YOGA","checkedInCount":1,"cancelledCount":1,"revenue":230000},{"classType":"BOXING","checkedInCount":0,"cancelledCount":0,"revenue":0},{"classType":"FITNESS","checkedInCount":3,"cancelledCount":2,"revenue":810000}],"month":"2026-12"}
HTTP_STATUS:200

# 1. MEMBER huỷ #7 (d=6 -> 0%)
{"booking":{"id":7,"trainer":{"id":6,"name":"Dang Mai Linh","category":"FITNESS","sessionPrice":175000,"sessionMinutes":60},"memberName":"Hoang Duc Anh","sessionDate":"2026-12-28","startTime":"07:00","price":175000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":0,"refundAmount":175000,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"08:00"}}
HTTP_STATUS:200

# 2. MEMBER huỷ #2 (d=2 -> 30%)
{"booking":{"id":2,"trainer":{"id":3,"name":"Pham Quoc Dung","category":"BOXING","sessionPrice":250000,"sessionMinutes":60},"memberName":"Tran Quoc Bao","sessionDate":"2026-12-24","startTime":"18:00","price":250000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":75000,"refundAmount":175000,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"19:00"}}
HTTP_STATUS:200

# 3. MEMBER huỷ #1 (d=0 -> 50% làm tròn lên 93000)
{"booking":{"id":1,"trainer":{"id":1,"name":"Nguyen Thu Ha","category":"YOGA","sessionPrice":185000,"sessionMinutes":60},"memberName":"Nguyen Minh Anh","sessionDate":"2026-12-22","startTime":"07:00","price":185000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":93000,"refundAmount":92000,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"08:00"}}
HTTP_STATUS:200

# 4. GYM huỷ #9 (hoàn cả rescheduleFee = 195000)
{"booking":{"id":9,"trainer":{"id":2,"name":"Le Minh Chau","category":"YOGA","sessionPrice":150000,"sessionMinutes":90},"memberName":"Dang Quang Vinh","sessionDate":"2026-12-27","startTime":"08:00","price":150000,"status":"CANCELLED","rescheduleCount":2,"rescheduleFee":45000,"cancelFee":0,"refundAmount":195000,"cancelledBy":"GYM","cancelledDate":"2026-12-22","endTime":"09:30"}}
HTTP_STATUS:200

# 5. MEMBER huỷ ca vắng mặt #14 (d=-3 -> phạt 100% = 250000, hoàn 0)
{"booking":{"id":14,"trainer":{"id":3,"name":"Pham Quoc Dung","category":"BOXING","sessionPrice":250000,"sessionMinutes":60},"memberName":"Cao Minh Tri","sessionDate":"2026-12-19","startTime":"19:00","price":250000,"status":"CANCELLED","rescheduleCount":0,"rescheduleFee":0,"cancelFee":250000,"refundAmount":0,"cancelledBy":"MEMBER","cancelledDate":"2026-12-22","endTime":"20:00"}}
HTTP_STATUS:200

# 6. Bên huỷ sai (#19) & huỷ buổi CHECKED_IN (#11)
{"error":"cancelledBy must be MEMBER or GYM"}
HTTP_STATUS:400
{"error":"Only BOOKED sessions can be updated"}
HTTP_STATUS:409

# 7. Check-in & đổi lịch sau CANCELLED (#2)
{"error":"Only BOOKED sessions can be updated"}
HTTP_STATUS:409
{"error":"Only BOOKED sessions can be updated"}
HTTP_STATUS:409

# 8. Báo cáo tháng 2026-11, 2026-12 (sau các thao tác) & tháng sai 2026-13
{"report":[{"classType":"YOGA","checkedInCount":1,"cancelledCount":0,"revenue":150000},{"classType":"BOXING","checkedInCount":1,"cancelledCount":0,"revenue":220000},{"classType":"FITNESS","checkedInCount":0,"cancelledCount":1,"revenue":150000}],"month":"2026-11"}
HTTP_STATUS:200
{"report":[{"classType":"YOGA","checkedInCount":1,"cancelledCount":3,"revenue":323000},{"classType":"BOXING","checkedInCount":0,"cancelledCount":2,"revenue":325000},{"classType":"FITNESS","checkedInCount":4,"cancelledCount":3,"revenue":1110000}],"month":"2026-12"}
HTTP_STATUS:200
{"error":"month must be a valid YYYY-MM month"}
HTTP_STATUS:400
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` (`checkInBooking`, dòng 280–283 của diff):<br>`Booking booking = bookingRepository.findById(bookingId).orElse(null);`<br>`if (booking == null \|\| booking.getStatus() != BookingStatus.BOOKED) { throw new ApiException(HttpStatus.CONFLICT, "Only BOOKED sessions can be checked in"); }` | Gộp chung trường hợp không tìm thấy ID với sai trạng thái nên trả **HTTP 409** thay vì **HTTP 404** (vi phạm quy tắc mục 3 & 4.1). Ví dụ với `init.sql` (chỉ có ID 1–22), gọi `POST /api/bookings/999/check-in` trả `409 {"error":"Only BOOKED sessions can be checked in"}` thay vì `404 {"error":"Booking not found"}`. | Gọi `Booking booking = findBooking(bookingId);` để ném `ApiException(HttpStatus.NOT_FOUND, "Booking not found")` khi không tồn tại, sau đó mới kiểm tra `booking.getStatus() != BookingStatus.BOOKED` để trả `409`. |
| 2 | `BookingService.java` (`rescheduleBooking`, dòng 317–319 của diff) & `BookingRepository.java` (dòng 148):<br>`bookingRepository.findByTrainerIdAndSessionDate(trainer.getId(), newDate).stream().filter(other -> !other.getId().equals(booking.getId())).anyMatch(...)` | Truy vấn **mọi** buổi của HLV trong `newDate` mà không lọc theo trạng thái hoạt động (`BOOKED`, `CHECKED_IN`), khiến cả buổi đã `CANCELLED` vẫn bị tính là đang giữ chỗ (vi phạm mục 4.2: buổi `CANCELLED` không giữ chỗ). Ví dụ trong `init.sql`, HLV #6 (`Dang Mai Linh`) có buổi `#6` ngày `2026-12-26 18:00` trạng thái `CANCELLED`; khi đổi buổi `#7` (cùng HLV #6) sang `2026-12-26 18:00`, hệ thống chặn nhầm với lỗi `409` dù khung giờ này thực tế đang trống. | Dùng lại phương thức `bookingRepository.findByTrainerIdAndSessionDateAndStatusIn(trainer.getId(), newDate, ACTIVE_STATUSES)` (chỉ xét `BOOKED` và `CHECKED_IN`) thay cho `findByTrainerIdAndSessionDate(...)`. |
| 3 | `BookingService.java` (`rescheduleBooking`, dòng 325 của diff):<br>`int fee = Math.round(booking.getPrice() * percent / 100 / 1000) * 1000;` | Phép chia nguyên `int / 100 / 1000` thực hiện **trước** `Math.round(...)` nên luôn cắt bỏ phần dư thay vì làm tròn đến nghìn đồng gần nhất (`>= 500` làm tròn lên, vi phạm quy tắc làm tròn mục 3 & 4.2). Ví dụ với buổi `#8` (`price = 185000`) trong `init.sql`: đổi sang `07:00` (`10%`, phí đúng `18 500 -> 19 000`) nhưng mã lỗi tính `185000 * 10 / 100 / 1000 = 18 -> 18 000` (thiếu 1 000 đồng); tương tự nếu đổi sang `>= 17:00` (`30%`, `55 500 -> 56 000`) bị tính sai thành `55 000`. | Tính làm tròn số nguyên half-up bằng kiểu `long` để tránh cắt phần dư và tràn số:<br>`int fee = (int) (((booking.getPrice() * (long) percent + 50_000L) / 100_000L) * 1_000L);` |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline ===
b2aa054 feat(4.3): add cancel booking, no-show rule, and monthly report
c4f3bcc feat(4.2): add reschedule with fee calculation and MySQL history
ba38891 feat(4.1): fix booking sort, add classType filter and check-in
8f7dc35 docs: add AGENTS.md, spec, and implementation plan
d69f07f chore: init starter-kit

=== git diff --stat d69f07f..HEAD ===
 AGENTS.md                                          |  31 ++
 docs/plan.md                                       | 111 ++++++
 docs/spec.md                                       | 108 ++++++
 fitslot-booking/backend/build.gradle               |   1 +
 .../com/fitslot/controller/BookingController.java  |  28 +-
 .../com/fitslot/controller/ReportController.java   |  20 +
 .../main/java/com/fitslot/dto/CancelRequest.java   |   3 +
 .../src/main/java/com/fitslot/dto/MonthlyRow.java  |   5 +
 .../java/com/fitslot/dto/RescheduleRequest.java    |   3 +
 .../fitslot/exception/GlobalExceptionHandler.java  |   6 +
 .../main/java/com/fitslot/model/RescheduleLog.java |  54 +++
 .../com/fitslot/repository/BookingRepository.java  |  31 +-
 .../repository/RescheduleLogRepository.java        |   9 +
 .../com/fitslot/repository/TrainerRepository.java  |   8 +
 .../java/com/fitslot/service/BookingService.java   | 154 +++++++-
 .../java/com/fitslot/service/ReportService.java    |  37 ++
 .../src/test/java/com/fitslot/BookingApiTest.java  | 268 +++++++++++++
 fitslot-booking/frontend/src/App.jsx               | 430 +++++++++++++++------
 fitslot-booking/frontend/src/api/bookingsApi.js    |  31 +-
 fitslot-booking/frontend/src/styles.css            | 137 +++++--
 fitslot-booking/frontend/vite.config.js            |   3 +-
 21 files changed, 1296 insertions(+), 182 deletions(-)

=== git status --short (trước commit submission.md) ===
 M submission.md

=== npm run build (fitslot-booking/frontend) ===
> fitslot-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.41 kB │ gzip:  0.28 kB
dist/assets/index-BzMbqscs.css    3.85 kB │ gzip:  1.58 kB
dist/assets/index-BSKsgMKL.js   154.28 kB │ gzip: 49.71 kB
✓ built in 701ms

Nhận xét phạm vi sửa: Không có tệp nào bị sửa ngoài phạm vi đề bài; toàn bộ thay đổi chỉ nằm trong tài liệu quy ước/đặc tả/kế hoạch (AGENTS.md, docs/), mã nguồn & kiểm thử backend/frontend (fitslot-booking/) và phiếu nộp bài (submission.md). Tệp sample-agent.diff được giữ nguyên hoàn toàn, và không có tệp .env, mật khẩu hay thư mục build nào bị đưa vào Git.
```
