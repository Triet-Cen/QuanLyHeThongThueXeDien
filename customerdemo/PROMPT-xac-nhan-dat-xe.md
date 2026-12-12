# Prompt cho Claude CLI: trang xác nhận đặt xe + trang sau khi bấm xác nhận

Đổi giao diện 2 trang theo bản demo, cùng chủ đề với các trang customer đã làm:
- `templates/user/booking-confirm.html` (GET `/bookings/confirm`, POST `/bookings/quote`) theo `customerdemo/xac-nhan.html`.
- `templates/user/booking-pending.html` (GET `/bookings/{id}`, trang hiện ra sau khi bấm xác nhận) theo `customerdemo/dat-xe.html`.
Style ở `customerdemo/demo.css` (phần "Trang xác nhận đặt xe" và các phần chung), JS ở cuối `customerdemo/demo.js` (phần "Trang xác nhận đặt xe"). Dùng `static/css/customer-v2.css` (nếu chưa có thì tạo từ `demo.css`, bỏ `.demo-bar` và `.demo-states`). Header/footer dùng fragment chung như trang home, không tự viết `<nav>`. Không dùng `customer.css`/`home.css`/`booking.css` cho 2 trang này nữa.

## booking-confirm.html
Bố cục: thanh 3 bước (Chọn xe ✓ · Xác nhận · Thanh toán), cột trái các thẻ, cột phải thẻ Chi phí dính khi cuộn; trên điện thoại có thanh dưới cùng cố định hiện tổng tiền + nút xác nhận.
- Thẻ xe: ảnh `quote.imageUrl` (trống thì ô "Chưa có ảnh"), `quote.modelName`, `quote.description`, các nhãn nhỏ: mã xe `XE${bookingForm.vehicleId}`, biển số `quote.licensePlate`.
- Thẻ Lịch thuê dạng dòng thời gian 2 điểm: Nhận xe / Trả xe với `Thứ, dd/MM/yyyy · HH:mm` (dùng `#temporals.format` + thứ tiếng Việt), trạm `quote.stationName`, "Trả lại đúng trạm nhận", và `quote.days` ngày tính thuê. Link "Đổi lịch" = link quay lại kết quả tìm kiếm đang có.
- Thẻ Mã giảm giá: ô nhập + nút "Áp dụng" trên một hàng. Khi đã có mã thì hiện chip mã + nút "Bỏ mã". Vẫn là form POST `/bookings/quote` hiện tại với đủ input ẩn `vehicleId, stationId, categoryId, modelId, startAt, endAt`, `th:field="*{couponCode}"`, nút `name="removeCoupon" value="true"` cho Bỏ mã, và khối lỗi `#fields`. (Nút "Áp dụng" chính là nút "Cập nhật báo giá / áp mã" cũ.)
- Thẻ "Trước khi đến nhận xe": checklist ngắn (CCCD + GPLX hạng B đã xác minh, khung giờ trạm, chính sách hủy). Bỏ câu về 24 giờ giữa 2 lượt thuê khỏi trang này (khách không cần biết).
- `quote.eligibilityError != null`: hộp cảnh báo đỏ ở đầu cột trái (nội dung lỗi + nút "Hồ sơ GPLX" `/profile/license`, "Cập nhật hồ sơ" `/profile`), nút xác nhận đổi chữ và bị khóa.
- `errorMessage`, `quoteError`: hộp cảnh báo đỏ ở đầu trang. `quote == null`: chỉ hiện cảnh báo + nút quay lại tìm xe.
- Thẻ Chi phí: Đơn giá/ngày, Số ngày, Tiền thuê, Giảm giá (hiện dấu −), Tổng thanh toán đậm. Giữ nhánh tổng = 0 (`totalAmount.signum() == 0`) với câu cảnh báo như cũ.

### Nút xác nhận và hộp xác nhận
- Form POST `/bookings` với `quoteToken` và `data-booking-submit` giữ nguyên.
- Có JS: bấm "Xác nhận đặt xe" mở hộp xác nhận (nền mờ, tên xe, lịch, trạm, tổng tiền, câu "lịch được giữ 15 phút, hết hạn chưa thanh toán thì đơn tự hủy", nút "Xem lại" và "Đồng ý và giữ lịch"). Nút "Đồng ý" là nút submit của chính form đó (hoặc gọi `form.requestSubmit()`), đổi sang trạng thái "Đang giữ lịch…" có vòng quay và bị khóa để không gửi 2 lần (`booking.js` đang khóa nút khi submit, giữ hoặc gộp logic đó). Esc hoặc bấm nền để đóng.
- Không có JS: nút submit form trực tiếp như hiện tại.

## booking-pending.html
Theo `customerdemo/dat-xe.html`: thanh 3 bước (Chọn xe ✓ · Xác nhận ✓ · Thanh toán), tiêu đề "Thanh toán đơn #id" khi còn giữ lịch, badge trạng thái dùng fragment badge (nếu đã tạo theo `PROMPT-don-thue.md`).
- `successMessage` (flash sau khi tạo đơn, hủy, gửi yêu cầu hoàn) hiện thành thông báo nổi ở đầu trang (toast tối màu có dấu ✓), tự ẩn sau khoảng 4–5 giây. `errorMessage` thành hộp đỏ.
- Hộp đếm ngược màu cam khi `activeHold`: giữ nguyên `data-active-hold`, `data-hold-countdown`, `data-server-now`, `data-hold-until`, `data-expired-message` vì `booking.js` dùng. Đếm ngược vẫn hiện giây.
- Cột trái: thẻ xe (ảnh mẫu xe, tên, biển số), thẻ Lịch thuê dạng dòng thời gian như trang xác nhận, thẻ "Khi đến nhận xe".
- Cột phải dính: Chi phí đã chốt (đơn giá đã chốt, số ngày, tiền thuê, mã giảm, tiền giảm, tổng), hạn giữ lịch `HH:mm dd/MM/yyyy`; các nút: "Thanh toán qua VNPay" (form POST `/bookings/{id}/vnpay` với `fees=false`, `invoiceKey`), "Xem hóa đơn", "Hủy đơn" dạng chữ. Giữ đủ các nhánh: RENTED (xem hóa đơn phí trả xe), BOOKED (hủy đơn đã đặt), hoàn tiền (form ngân hàng/số tài khoản/chủ tài khoản/lời nhắn, trạng thái PENDING/PROCESSING/COMPLETED), đơn đã hủy (gợi ý tìm xe khác).
- Nút hủy: hỏi lại bằng hộp xác nhận cùng kiểu (không dùng `confirm()` của trình duyệt), không JS thì submit thẳng.

## Không được làm hỏng
- Không đổi controller, `BookingService`, `BookingSession`, tên tham số form, `quoteToken`, `invoiceKey`.
- Không gọi thêm logic đổi trạng thái trong GET.
- Theo AGENTS.md: không sửa `SecurityConfig`, `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Từ tìm xe hoặc chi tiết xe → trang xác nhận → áp mã đúng / mã sai / bỏ mã → xác nhận → sang trang đơn có toast + đếm ngược → thanh toán VNPay sandbox → quay về.
- Khách chưa xác minh GPLX: hộp đỏ, nút khóa.
- Bấm xác nhận 2 lần nhanh: chỉ tạo 1 đơn. Tải lại trang sau khi tạo đơn: không tạo đơn mới.
- Hủy đơn chờ thanh toán, hủy đơn đã đặt, gửi yêu cầu hoàn tiền.
- Xem ở độ rộng 390px. Chạy `BookingSecurityTests` và các test của rental/payment.
