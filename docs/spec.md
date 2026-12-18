# FitSlot · Đặc tả nghiệp vụ 4.1–4.3

Các ví dụ độc lập dùng dữ liệu ban đầu trong `fitslot-booking/database/init.sql` và `TODAY = 2026-12-22`. Ứng dụng đọc ngày qua `FITSLOT_TODAY`. Mọi khoảng cách ngày tính theo ngày lịch, không phụ thuộc giờ máy. Ngày phải tồn tại và có dạng `YYYY-MM-DD`.

Starter-kit đã có `GET /api/health`, `GET /api/trainers`, `GET /api/bookings` và `POST /api/bookings`. Các đường dẫn mới, tên trường yêu cầu và phản hồi dưới đây là đề xuất để triển khai và kiểm thử nhất quán. Giữ nguyên hành vi tạo buổi và cấu trúc `{"bookings":[...]}` của danh sách.

| HTTP | Khi nào trả về |
| --- | --- |
| 200 | Truy vấn hoặc thao tác 4.1–4.3 thành công |
| 400 | Thiếu trường bắt buộc, JSON sai, giá trị bộ lọc, lịch đích, bên huỷ hoặc tháng không hợp lệ |
| 404 | Không tìm thấy buổi theo ID, kể cả khi xem lịch sử |
| 409 | Buổi tồn tại nhưng sai trạng thái, ngoài hạn thao tác, hết lượt đổi hoặc trùng lịch HLV |

Mọi lỗi trên trả `{"error":"..."}` với thông báo cụ thể. Yêu cầu thất bại giữ nguyên buổi, số tiền và lịch sử. Sau thao tác thành công, UI tải lại dữ liệu với bộ lọc hiện tại. Nếu buổi vừa cập nhật không còn khớp bộ lọc thì dòng đó biến mất.

## 4.1 Danh sách, lọc và check-in

### Danh sách

`GET /api/bookings?classType=YOGA&status=BOOKED` trả các buổi thỏa **đồng thời** hai điều kiện. Mỗi tham số có thể bỏ qua hoặc để rỗng để không giới hạn theo tiêu chí đó.

- `classType` đối chiếu `trainer.category`, nhận `YOGA`, `BOXING` hoặc `FITNESS`.
- `status` nhận `BOOKED`, `CHECKED_IN` hoặc `CANCELLED`. Cả hai bộ lọc phân biệt hoa thường. Ví dụ `classType=yoga` hoặc `status=DONE` trả 400.
- Luôn sắp xếp tăng dần theo `sessionDate`, rồi `startTime`, rồi `id` dạng số. Hai buổi cùng ngày, cùng giờ có ID 2 và 10 phải trả 2 trước 10. Không có kết quả trả `{"bookings":[]}`.
- Với mẫu gốc, ba ID đầu là 18, 17, 16. Ngày 24/12 có #10 lúc 06:30 trước #2 lúc 18:00. Lọc `YOGA` và `BOOKED` cho đúng chuỗi 1, 8, 9, 21.

### Check-in

`POST /api/bookings/{id}/check-in` chỉ chuyển `BOOKED → CHECKED_IN` khi `sessionDate == TODAY`. Không xét giờ bắt đầu. Trả buổi đã lưu trong trường `booking`. Giữ nguyên giá, phí và lịch sử.

UI có hai bộ lọc độc lập và chỉ bật check-in cho buổi đủ điều kiện. Với mẫu gốc, #1 thành công một lần, gọi lại trả 409. #2 ở tương lai, #14 đã qua ngày, #11 đã check-in và #6 đã huỷ đều trả 409. ID không tồn tại trả 404.

## 4.2 Đổi lịch và lịch sử

`POST /api/bookings/{id}/reschedule` nhận ví dụ `{"newDate":"2026-12-26","newStartTime":"11:30"}`. UI cho nhập ngày, giờ và hiển thị phí từng lần, tổng phí và lịch sử.

### Điều kiện và trường hợp biên

1. Chỉ đổi buổi `BOOKED` có `rescheduleCount < 2` và `sessionDate >= TODAY + 1 ngày`. Buổi ngày mai còn hạn, buổi hôm nay hoặc quá hạn trả 409. Lần thứ hai được phép, lần thứ ba trả 409 kể cả khi chưa có bản ghi lịch sử như #9.
2. Lấy `sessionDate` **ngay trước lần đổi này** làm mốc. Đòi hỏi `TODAY < newDate <= sessionDate + 7 ngày`. Có thể dời sớm hơn nếu vẫn sau hôm nay hoặc giữ ngày và đổi giờ. Giữ nguyên cả ngày lẫn giờ trả 400. Với #8 ngày 25/12, chấp nhận 23/12 đến hết 01/01/2027, từ chối 22/12 và 02/01/2027.
3. `newStartTime` đúng `HH:mm` 24 giờ, phút `00` hoặc `30`. Toàn bộ buổi nằm trong 06:00–22:00. Tính giờ kết thúc bằng giờ bắt đầu cộng `trainer.sessionMinutes`. Buổi 90 phút bắt đầu 06:00 hoặc 20:30 hợp lệ, 21:00 quá muộn. Các giá trị `6:00`, `05:30`, `09:15`, `12:00:00`, `24:00` trả 400.
4. Xét các buổi **khác ID**, cùng HLV, cùng ngày mới và trạng thái `BOOKED` hoặc `CHECKED_IN`. Hai khoảng `[start, end)` trùng khi `newStart < otherEnd && otherStart < newEnd`. Trùng một phần cũng trả 409. Buổi `CANCELLED` không giữ chỗ.
5. Ví dụ HLV #4 có buổi #5 ngày 26/12 từ 17:00 đến 18:30. Chuyển #4 đến 18:00 hôm đó bị từ chối, 18:30 được phép. Chuyển #7 đến 18:00 ngày 26/12 được phép vì #6 của cùng HLV đã huỷ.

### Phí và lưu dữ liệu

Lấy `booking.price` nhân tỷ lệ theo **giờ bắt đầu mới**. Làm tròn phí của từng lần đến nghìn đồng, dư từ 500 đồng làm tròn lên, dưới 500 đồng bỏ phần dư. Không tính phí trên phí đã thu.

| Giờ mới | Tỷ lệ | Ví dụ với giá 185 000 đồng |
| --- | ---: | ---: |
| Trước 12:00, kể cả 11:30 | 10% | 18 500 → 19 000 |
| Từ 12:00 đến trước 17:00, kể cả 16:30 | 20% | 37 000 |
| Từ 17:00 | 30% | 55 500 → 56 000 |

Trong một giao dịch MySQL, lưu ngày và giờ mới, tăng `rescheduleCount` thêm 1, cộng phí lần này vào `rescheduleFee` và thêm đúng một dòng lịch sử. Giữ nguyên HLV, giá và trạng thái. Nếu ghi lịch sử lỗi, hoàn tác toàn bộ giao dịch.

Mỗi dòng lịch sử có ID, `bookingId`, ngày và giờ bắt đầu cũ và mới, phí lần này và ngày đổi `TODAY`. Phản hồi đổi lịch gồm `booking`, `fee` và `history`. `GET /api/bookings/{id}` trả `booking` và `history` theo ID lịch sử tăng dần, kể cả sau khi khởi động lại backend. Trả mảng rỗng khi chưa có dòng nào. Không suy diễn lịch sử từ số lần hay tổng phí trong dữ liệu mẫu.

**Ca nối tiếp.** Đổi #8 sang 26/12 lúc 11:30 rồi 27/12 lúc 12:00. Phí lần lượt 19 000 và 37 000 đồng, tổng 56 000 đồng. Dòng thứ hai có lịch cũ là 26/12 lúc 11:30. Đổi tiếp sang 28/12 lúc 17:00 trả 409, lịch sử vẫn có hai dòng.

## 4.3 Huỷ buổi và báo cáo tháng

### Huỷ buổi

`POST /api/bookings/{id}/cancel` nhận `{"cancelledBy":"MEMBER"}` hoặc `{"cancelledBy":"GYM"}`. Thiếu hoặc sai bên huỷ trả 400. Chỉ cho huỷ `BOOKED`. Huỷ lại hoặc huỷ buổi `CHECKED_IN` trả 409. UI cho chọn bên huỷ và hiển thị tiền phạt, tiền hoàn từ phản hồi `booking`.

Đặt `d = sessionDate − TODAY` theo ngày lịch. Với `MEMBER`, tính `cancelFee` trên `price`, làm tròn như mục 4.2 rồi lấy `refundAmount = price − cancelFee`. Không hoàn `rescheduleFee`. Với `GYM`, luôn miễn phạt và hoàn cả giá buổi lẫn tổng phí đổi lịch.

| Bên huỷ | d | Phạt trên giá | Ví dụ mẫu | Phạt / hoàn (đồng) |
| --- | --- | ---: | --- | ---: |
| MEMBER | ≥ 3 | 0% | #8, đúng 3 ngày | 0 / 185 000 |
| MEMBER | 1–2 | 30% | #4, còn 1 ngày | 66 000 / 154 000 |
| MEMBER | 1–2 | 30% | #2, còn 2 ngày | 75 000 / 175 000 |
| MEMBER | 0 | 50% | #1, 92 500 làm tròn lên | 93 000 / 92 000 |
| MEMBER | < 0 | 100% | #14, quá 3 ngày | 250 000 / 0 |
| GYM | Mọi ngày | 0% | #9, đã trả 45 000 phí đổi | 0 / 195 000 |

Lưu cùng lúc `status=CANCELLED`, `cancelledBy`, `cancelledDate=TODAY`, `cancelFee` và `refundAmount`. Giữ nguyên `price`, `rescheduleFee`, ngày tập và lịch sử để đối soát. Nếu #9 do MEMBER huỷ thì chỉ hoàn 150 000 đồng.

### Quyết định về học viên vắng mặt

**Câu hỏi.** Với buổi còn `BOOKED` nhưng `sessionDate < TODAY`, có cho phép huỷ sau ngày tập không và ai chịu chi phí?

**Quyết định.** Cho phép huỷ thủ công. Khi MEMBER huỷ, thu đúng 100% giá gốc (`cancelFee = price`), giữ toàn bộ phí đổi lịch và đặt `refundAmount=0`. Khi GYM huỷ, `cancelFee=0` và hoàn 100% `price + rescheduleFee`. Cả hai trường hợp đều chuyển `CANCELLED` và ghi `cancelled_date=TODAY`. Trước khi có yêu cầu huỷ, buổi vẫn là `BOOKED`.

**Lý do.** Khi học viên vắng mặt, HLV đã dành khung giờ đó và không thể bán lại buổi đã qua. Nếu phòng tập chịu trách nhiệm, học viên được nhận lại toàn bộ tiền đã trả. Việc ghi bên huỷ giúp phân biệt hai tình huống khi đối soát.

**Ca kiểm #14.** Bắt đầu với buổi ngày 19/12/2026, `BOOKED`, giá 250 000 đồng, phí đổi 0. Ngày 22/12/2026 gửi `POST /api/bookings/14/cancel` với `{"cancelledBy":"MEMBER"}`. Mong đợi 200, `CANCELLED`, `cancelledBy=MEMBER`, `cancelled_date=2026-12-22`, `cancelFee=250000` và `refundAmount=0`. Gọi lại trả 409. Trên dữ liệu gốc độc lập, GYM huỷ #14 thì hoàn 250 000 đồng.

### Báo cáo tháng

`GET /api/reports/monthly?month=2026-12` nhận tháng bắt buộc đúng `YYYY-MM` với tháng 01–12. Thiếu, rỗng, `2026-2`, `2026-00` hoặc `2026-13` trả 400. UI có ô chọn tháng và bảng doanh thu theo loại lớp.

- Chọn theo `sessionDate` hiện lưu, từ đầu tháng đến trước đầu tháng kế tiếp, kể cả khi qua năm. Ngày huỷ và ngày ghi lịch sử không quyết định tháng báo cáo.
- Luôn trả đủ ba dòng `YOGA`, `BOXING`, `FITNESS`, mỗi dòng có `classType` và `revenue`. Loại không phát sinh doanh thu có giá trị 0.
- Với mỗi loại, `revenue = SUM(price + rescheduleFee - refundAmount)` trên các buổi `CHECKED_IN` và `CANCELLED`. Mỗi buổi tính một lần. Bỏ qua `BOOKED` kể cả khi quá hạn. Không cộng thêm `cancelFee` vì phần phạt đã nằm trong số tiền giữ lại.

| Dữ liệu đối chiếu | YOGA | BOXING | FITNESS | Tổng (đồng) |
| --- | ---: | ---: | ---: | ---: |
| 2026-12, mẫu gốc | 230 000 | 0 | 810 000 | 1 040 000 |
| 2026-12, chỉ MEMBER huỷ #14 | 230 000 | 250 000 | 810 000 | 1 290 000 |
| 2027-01, mẫu gốc | 0 | 0 | 0 | 0 |

## Ngoài phạm vi (Out of scope)

- Không tự động chuyển trạng thái buổi quá hạn, thêm trạng thái vắng mặt hoặc check-in bù.
- Không đổi HLV, giá gốc hay thời lượng khi đổi lịch. Không tạo lại các lần đổi cũ thiếu dữ liệu.
- Không xử lý giao dịch ngân hàng, gửi thông báo, xây dựng đăng nhập hoặc báo cáo theo ngày thu tiền. Phạm vi tài chính ở đây là tính, lưu và tổng hợp số tiền.
