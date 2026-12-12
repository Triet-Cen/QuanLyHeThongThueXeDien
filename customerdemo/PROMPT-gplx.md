# Prompt cho Claude CLI: đổi giao diện trang Giấy phép lái xe

Đổi giao diện `templates/user/license.html` (controller `license/controllers/DrivingLicenseController`, route `/profile/license`) theo phần "Giấy phép lái xe" trong bản demo `customerdemo/ho-so.html`.
Đọc `customerdemo/PLAN.md` trước. Dùng `static/css/customer-v2.css` (nếu chưa có thì tạo từ `customerdemo/demo.css`, bỏ khối `.demo-bar`). Trang này không dùng `profile.css`/`license.css` nữa.

## Bố cục đích
- Header/footer giống trang home (dùng fragment chung, không tự viết `<nav>`). Giữ link "Tiếp tục đặt xe" khi `session.bookingSelection != null`, vì khách thường bị đưa sang đây giữa lúc đặt xe.
- Bố cục tài khoản 2 cột như demo: menu trái (Thông tin cá nhân → `/profile`, Giấy phép lái xe → `/profile/license` đang active, Đơn của tôi → `/bookings`, Đăng xuất là form POST `/logout`), nội dung phải.
- Thẻ "GPLX hiện hành":
  - Chưa khai báo (`license == null`): khung trống, badge xám "Chưa tải lên", một câu nhắc cần GPLX hạng B đã xác minh mới đặt được xe.
  - Có GPLX: khối trạng thái màu theo `license.verificationStatus` (so với hằng `DrivingLicense.VERIFIED` = "Đã xác minh" → xanh lá có dấu ✓; `UNVERIFIED` = "Chưa xác minh" → cam "Đang chờ nhân viên duyệt"; `REJECTED` = "Từ chối" → đỏ "Bị từ chối, vui lòng gửi lại"; giá trị khác → xám, in nguyên). Dùng `th:switch` hoặc fragment badge, không in chuỗi thô.
  - Bên dưới: số GPLX, hạng, ngày cấp, ngày hết hạn dạng lưới 2 cột; thời điểm xác minh nếu có; ảnh GPLX `@{/profile/license/image}` bo góc, bấm vào mở ảnh lớn ở tab mới.
- Thẻ "Gửi thông tin xác minh": form 2 cột như demo (số GPLX, hạng, ngày cấp, ngày hết hạn), ô chọn ảnh làm thành vùng kéo-thả có viền nét đứt giống `.upload` trong demo, có xem trước ảnh đã chọn bằng JS (FileReader) và báo lỗi ngay nếu file > 1 MB hoặc không phải PNG/JPEG. Giữ câu lưu ý: gửi mới sẽ thay bản cũ và chuyển về Chưa xác minh.
- Thông báo `successMessage` / `errorMessage` thành hộp thông báo xanh/đỏ ở đầu nội dung.

## Không được làm hỏng
- Giữ nguyên form: `th:action="@{/profile/license}"`, `method="post"`, `enctype="multipart/form-data"`, `th:object="${licenseForm}"`, các `th:field` (`licenseNumber`, `licenseClass`, `issueDate`, `expiryDate`, `image`), `accept="image/png,image/jpeg"`, `required`, và khối lỗi `#fields`. Vùng kéo-thả vẫn phải dùng chính `<input type="file" th:field="*{image}">` (ẩn bằng CSS, bọc trong `<label>`), không thay bằng input khác.
- Không đổi controller, validation hay luồng upload ảnh.
- Theo AGENTS.md: không sửa `SecurityConfig`, `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Khách chưa có GPLX, khách có GPLX ở cả 3 trạng thái (đổi tạm trong DB local hoặc để Staff duyệt/từ chối).
- Gửi form hợp lệ; gửi thiếu trường; ảnh > 1 MB; file không phải ảnh.
- Từ luồng đặt xe bị chặn vì chưa xác minh GPLX, link "Tiếp tục đặt xe" vẫn hiện.
- Xem ở độ rộng 390px. Chạy test của package license nếu có.
