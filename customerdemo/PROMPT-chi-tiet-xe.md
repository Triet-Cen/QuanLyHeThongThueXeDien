# Prompt cho Claude CLI: đổi giao diện trang chi tiết mẫu xe

Đổi giao diện trang chi tiết mẫu xe `templates/user/model-detail.html` (route `GET /models/{id}`, controller `vehicle/controllers/CustomerVehicleModelController`) theo bản demo `customerdemo/chi-tiet-xe.html`.
Đọc `customerdemo/PLAN.md` trước. Dùng chung `static/css/customer-v2.css` đã tạo khi làm trang home (nếu chưa có thì tạo từ `customerdemo/demo.css`, bỏ khối `.demo-bar`).

## Bố cục đích (theo demo)
- Breadcrumb: Trang chủ / Mẫu xe / tên mẫu xe.
- Cột trái: ảnh lớn của mẫu xe (`vehicleModel.imageUrl`, nếu trống thì hiện ô "Chưa có ảnh"), tên, hãng · số chỗ, mô tả, các ô thông số (chỉ dùng thông tin thật đang có trong `VehicleModel`, không bịa thông số như quãng đường hay dung tích cốp nếu entity không có).
- Thẻ "Xe đang có tại các trạm": mỗi xe một dòng gồm tên trạm, biển số, thanh mức pin (`batteryLevel`), màu xe, badge trạng thái màu (Available = xanh lá "Sẵn sàng", Booked = cam "Đã đặt", Rented = xanh dương "Đang cho thuê", Maintenance = xám "Đang bảo trì"). Giữ chip lọc theo trạng thái.
- Cột phải (dính khi cuộn): khung giá + form chọn lịch đặt xe.

## Khung giá + form đặt xe
- Giá/ngày: lấy giống trang home, dùng `rentalQuoteService.displayDailyRates(today)` (xem `AuthController` khoảng dòng 130) rồi lấy theo `modelId`. Nếu không có giá thì hiện "Chưa có giá thuê" và khóa nút đặt.
- Form gửi thẳng vào luồng đặt xe đang có, không viết luồng mới:
  `GET /vehicles` với `bookModelId=${vehicleModel.modelId}`, `checkAvailability=true`, `stationId`, `startAt`, `endAt`
  (xem `VehicleSearchController.bookModel`: hợp lệ và còn xe thì redirect `/bookings/confirm`, ngược lại trả về `user/model-booking` kèm lỗi).
- Danh sách trạm trong form: dùng `searchService.bookingStations(modelId)` (thêm vào model trong `CustomerVehicleModelController`). Nếu rỗng thì hiện "Mẫu xe này hiện chưa mở đặt tại trạm nào" thay cho form.
- Ô "Tạm tính" tính bằng JS ngay trên trang: số ngày = làm tròn lên theo mỗi 24 giờ (giống ghi chú ở trang home), tạm tính = giá/ngày × số ngày. Ghi rõ "Giá chốt khi xác nhận đơn".
- Input `datetime-local` giữ `step="1"` như form hiện tại.

## Không được làm hỏng
- Fragment navbar/footer: nếu trang home đã chuyển sang fragment mới thì dùng fragment đó; nếu vẫn là `home :: customer-navigation(true, false)` và `home :: customer-footer(true)` thì giữ.
- `static/js/vehicle-search.js` lọc trạng thái dựa vào `.ev-home #vehicle-list`, `.ev-vehicle-filters`, nút `[data-vehicle-category]`, thẻ `.vehicle-card[data-category-id]`, `.ev-catalog-status`, `.ev-filter-empty`, `data-item-label="xe"`. Giữ các class/data đó (thêm class demo bên cạnh) hoặc sửa JS cho khớp, và kiểm tra lọc vẫn chạy ở cả trang home.
- Controller hiện gọi `principal.getName()`; không đổi quy tắc bảo mật của `/models/**` (không sửa `SecurityConfig`).
- Theo AGENTS.md: không sửa `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Mở `/models/{id}` của một mẫu có xe và một mẫu không có xe / không có giá.
- Đặt thử: chọn trạm + lịch hợp lệ phải sang `/bookings/confirm`; chọn lịch đã kín phải hiện lỗi ở `model-booking`.
- Lọc chip trạng thái, xem ở độ rộng 390px.
- Chạy các test liên quan (`BookingSecurityTests`, test của vehicle/search nếu có).
