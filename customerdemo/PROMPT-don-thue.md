# Prompt cho Claude CLI: đổi giao diện "Đơn thuê của tôi"

Đổi giao diện `templates/user/bookings.html` (route `GET /bookings`, `rental/controllers/BookingController.list`) theo bản demo `customerdemo/don-cua-toi.html`.
Đọc `customerdemo/PLAN.md` trước. Dùng `static/css/customer-v2.css` (nếu chưa có thì tạo từ `customerdemo/demo.css`, bỏ khối `.demo-bar`).

## Bố cục đích
- Header/footer giống trang home (dùng fragment navbar/footer đang dùng cho home và chi tiết xe, không tự viết `<nav>` riêng nữa).
- Tiêu đề "Đơn của tôi" + một dòng mô tả ngắn.
- Tab lọc theo trạng thái, có số đếm: Tất cả · Chờ thanh toán · Sắp tới · Đang thuê · Hoàn tất · Đã hủy. Lọc phía trình duyệt bằng JS (`data-status` trên từng thẻ), giống `customerdemo/demo.js` phần `.tabs[data-tabs]`. Tab không có đơn thì hiện ô trống "Không có đơn nào ở mục này" + nút Tìm xe.
- Mỗi đơn là một thẻ ngang: ảnh mẫu xe (`rental.vehicle.vehicleModel.imageUrl`, trống thì hiện ô "Chưa có ảnh"), tên mẫu xe, badge trạng thái, mã đơn `#rentalId`, biển số, trạm nhận (`rental.pickupStation.stationName`), thời gian nhận → trả (định dạng `HH:mm dd/MM/yyyy`), tổng tiền (`totalAmount`, định dạng có dấu chấm như các trang khác).
- Cột hành động bên phải, theo trạng thái:
  - Chờ thanh toán còn hạn: nút chính "Thanh toán" (link `/bookings/{id}`) + chữ nhỏ "Còn hạn đến HH:mm".
  - BOOKED: "Xem đơn" + "Hủy đơn" (link sang `/bookings/{id}`, việc hủy vẫn làm ở trang chi tiết như hiện tại, không thêm form POST mới ở đây).
  - RENTED: "Xem đơn" + chữ nhỏ "Trả xe trước HH:mm dd/MM".
  - COMPLETED: "Xem đơn".
  - CANCELLED / NO_SHOW / chờ thanh toán đã hết hạn: "Xem đơn".
- Danh sách trống hoàn toàn: ô trống thân thiện + nút "Tìm xe" về `/home#vehicle-search`.

## Trạng thái (quan trọng)
Trạng thái trong DB không đồng nhất. Ánh xạ như sau, không phân biệt hoa thường:
| Giá trị | Nhãn | Badge | data-status |
|---|---|---|---|
| `PENDING_PAYMENT`, `CHỜ THANH TOÁN` (dùng `rental.isPending()`) còn hạn | Chờ thanh toán | cam | pending |
| `isPending()` nhưng hết hạn giữ lịch | Hết hạn giữ lịch | xám | cancelled |
| `BOOKED` | Đã đặt | xanh lá | booked |
| `RENTED` / `Rented` | Đang thuê | xanh dương | rented |
| `COMPLETED` | Hoàn tất | xám | done |
| `CANCELLED` | Đã hủy | đỏ | cancelled |
| `NO_SHOW` | Không đến nhận xe | đỏ | cancelled |
| giá trị khác | in nguyên giá trị | xám | all |
Viết phần ánh xạ này thành một fragment dùng lại được, ví dụ `templates/user/fragment/status-badge.html` (`th:fragment="rentalStatus(rental, now)"`), để trang chi tiết đơn dùng lại sau.
Để biết còn hạn giữ lịch hay không, thêm `model.addAttribute("now", ...)` trong `BookingController.list` lấy từ `RentalClock` đang inject sẵn, rồi dùng `rental.hasActiveHold(now)`. Không gọi `transition()` hay đổi trạng thái đơn trong request GET này.

## Không được làm hỏng
- Không đổi `BookingService.own(...)`, không đổi route.
- Test `BookingSecurityTests.pendingAndListTemplatesRender` đang render trang này: chạy lại sau khi sửa (lưu ý test này vốn phụ thuộc múi giờ máy).
- Theo AGENTS.md: không sửa `SecurityConfig`, `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Đăng nhập khách có đơn ở nhiều trạng thái (tạo bằng cách đặt + thanh toán sandbox, hoặc sửa tạm trong DB local), bấm qua từng tab.
- Khách chưa có đơn nào.
- Xem ở độ rộng 390px.
