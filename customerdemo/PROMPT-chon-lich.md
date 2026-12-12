# Prompt cho Claude CLI: ô chọn ngày giờ nhận/trả xe

Mẫu tham khảo: `customerdemo/chon-lich.html` (style cuối `customerdemo/demo.css`, code ở phần "Mẫu chọn lịch" cuối `customerdemo/demo.js`).
MẪU ĐƯỢC CHỌN: A (lịch 2 tháng, bấm ngày nhận rồi ngày trả; giờ nhận và giờ trả chọn bằng bánh xe vuốt lên xuống: cột giờ chỉ có 07–11 và 13–17, cột phút bước 5 phút, chọn ra ngoài khung thì tự kéo về mốc gần nhất, giống `wheelCol`/`timeWheel`/`clampTime` trong demo.js; trên màn hình < 900px lịch chỉ hiện 1 tháng, có nút chuyển tháng).

## Phần 0: khung giờ giao/nhận xe (quy tắc mới)
Khách chỉ được chọn giờ nhận xe và giờ trả xe trong khung **07:30–11:30** và **13:00–17:00** (tính cả 2 đầu mốc, nghỉ trưa 11:30–13:00). Áp dụng cho form tìm xe và form đặt xe.
- Đặt quy tắc ở một chỗ dùng chung phía server, ví dụ class `RentalHours` (hằng số các khung giờ + hàm `isWithinOpeningHours(LocalTime)`), không viết cứng rải rác.
- Kiểm tra phía server, không chỉ ở JS: thêm vào validation của `VehicleSearchForm` (ví dụ `@AssertTrue` hoặc validator riêng) và vào chỗ `BookingService` kiểm tra lịch trước khi tạo đơn, để gọi thẳng URL cũng bị chặn. Thông báo lỗi: "Trạm chỉ giao và nhận xe từ 07:30 đến 11:30 và từ 13:00 đến 17:00."
- Ghi chú dưới bộ chọn cho khách thấy khung giờ này. Câu "Thời gian theo giờ Việt Nam (UTC+7)" trong `home.html` giữ lại.
- Không đổi cách tính số ngày thuê (vẫn làm tròn lên mỗi 24 giờ).
- Thêm test đơn vị cho `RentalHours` (07:29 sai, 07:30 đúng, 11:30 đúng, 11:31 sai, 12:00 sai, 13:00 đúng, 17:00 đúng, 17:01 sai) và một test cho validation của form tìm xe.
- Ghi quy tắc mới này vào `docs/Dac_ta_Nghiep_vu_va_Luong_He_thong_Cho_Codex.md` (mục quy tắc đặt xe) để báo cáo luận văn khớp với code.

## Phần 1: bỏ giây, ngày trước tháng (làm dù chọn mẫu nào)
1. Tìm tất cả `step="1"` trên input `datetime-local` trong `templates/` (ít nhất `home.html`, `user/model-booking.html`, và form đặt xe ở `user/model-detail.html` nếu đã có). Bỏ `step="1"` (mặc định bước 60 giây, trình duyệt sẽ không hiện ô giây).
2. Các input này đang dùng `th:field` với `LocalDateTime`, nên value có thể ra dạng có giây `2026-12-12T08:00:00`. Đổi sang
   `th:value="${searchForm.startAt != null ? #temporals.format(searchForm.startAt, 'yyyy-MM-dd''T''HH:mm') : ''}"` + `name`/`id` tương ứng (hoặc giữ `th:field` nếu kiểm tra thấy value đã không có giây).
3. Tìm mọi chỗ hiển thị ngày giờ thuê cho khách có `HH:mm:ss` (`grep -rn "HH:mm:ss" templates/`): `home.html` (kết quả tìm kiếm), `user/booking-confirm.html`, `user/booking-pending.html`, `user/payment-invoice.html`... Đổi thành `HH:mm dd/MM/yyyy` (ngày trước tháng, không giây). Riêng đồng hồ đếm ngược giữ lịch 15 phút vẫn giữ giây.
4. Server: `VehicleSearchForm.startAt/endAt` dùng `@DateTimeFormat(iso = ISO.DATE_TIME)`, nhận được `yyyy-MM-ddTHH:mm` không có giây. Kiểm tra lại `BookingForm` cùng kiểu. Không đổi định dạng server nhận.

Lưu ý: input `datetime-local` gốc của trình duyệt hiển thị theo ngôn ngữ của máy (Windows tiếng Anh sẽ ra tháng/ngày). Muốn luôn ra dd/MM/yyyy thì phải làm Phần 2.

## Phần 2: thay bằng bộ chọn lịch tự làm
- Viết thành `static/js/rental-picker.js` + style trong `customer-v2.css`, không dùng thư viện ngoài.
- Bộ chọn chỉ là giao diện. Giá trị thật vẫn gửi bằng 2 input ẩn `name="startAt"` và `name="endAt"` dạng `yyyy-MM-ddTHH:mm`, nên controller và validation giữ nguyên. Khi trang load lại sau lỗi validate, bộ chọn phải đọc giá trị từ 2 input ẩn này để hiện lại lịch đã chọn.
- Hiển thị: `Thứ Bảy, 12/12/2026 · 08:00`. Tuần bắt đầu từ Thứ Hai.
- Chọn giờ bằng bánh xe (scroll-snap, không thư viện): vuốt trên điện thoại, lăn chuột hoặc kéo chuột trên máy tính, phím mũi tên khi focus, bấm vào số để nhảy tới. Có dải nền ở giữa đánh dấu giá trị đang chọn và mờ dần trên/dưới.
- Ngày đã qua bị khóa. Hôm nay chỉ cho chọn giờ sau hiện tại ít nhất 1 tiếng và còn nằm trong khung giờ; nếu hôm nay đã qua 16:00 thì khóa luôn ngày hôm nay.
- Khung tóm tắt dưới bộ chọn: giờ nhận, giờ trả, số ngày tính thuê = làm tròn lên theo mỗi 24 giờ (phải khớp cách `RentalQuoteService` tính), báo lỗi ngay nếu giờ trả không sau giờ nhận. Không hiện giá trị kỹ thuật (startAt, endAt, chuỗi ISO) cho khách.
- Gắn vào cả 3 chỗ: form tìm xe ở `home.html` (dùng cùng `vehicle-search.js`, đừng làm hỏng lọc mẫu xe), `user/model-booking.html`, và form đặt xe ở trang chi tiết mẫu xe nếu đã có.
- Không có JS (hoặc JS lỗi) thì vẫn phải gửi form được: render sẵn 2 input `datetime-local` (đã bỏ giây), JS chạy thì ẩn chúng đi và hiện bộ chọn.
- Theo AGENTS.md: không sửa `SecurityConfig`, `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Chọn 07:00, 12:00, 17:30 trên bánh xe phải tự kéo về 07:30 / 11:30 hoặc 13:00 / 17:00. Gửi tay URL `/vehicles?...startAt=2026-12-20T12:00...` phải ra lỗi khung giờ.
- Tìm xe hợp lệ ra kết quả; trả trước nhận ra lỗi; bỏ trống ra lỗi và load lại vẫn giữ lịch đã chọn.
- Đặt xe từ trang chi tiết sang `/bookings/confirm`, các trang xác nhận/chờ thanh toán/hóa đơn hiện `HH:mm dd/MM/yyyy`.
- Thử trên Chrome đặt ngôn ngữ tiếng Anh: vẫn hiện ngày trước tháng.
- Xem ở độ rộng 390px. Chạy `BookingSecurityTests` và test của search.
