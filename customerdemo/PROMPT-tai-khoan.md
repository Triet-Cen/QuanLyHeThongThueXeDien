# Prompt cho Claude CLI: đổi giao diện trang Thông tin tài khoản

Đổi giao diện `templates/user/profile.html` (controller `auth/controllers/CustomerProfileController`, `GET/POST /profile`) theo phần "Thông tin cá nhân" trong bản demo `customerdemo/ho-so.html`.
Đọc `customerdemo/PLAN.md` trước. Dùng `static/css/customer-v2.css` (nếu chưa có thì tạo từ `customerdemo/demo.css`, bỏ khối `.demo-bar`). Trang này không dùng `profile.css` nữa.
Nếu trang GPLX (`user/license.html`) đã được làm theo `customerdemo/PROMPT-gplx.md`, dùng đúng bố cục 2 cột và menu tài khoản của trang đó để 2 trang giống nhau. Tốt nhất tách menu trái thành fragment `templates/user/fragment/account-menu.html` (`th:fragment="accountMenu(active)"`, active = `profile` | `license`) rồi cả 2 trang cùng dùng.

## Bố cục đích
- Header/footer giống trang home (fragment chung, không tự viết `<nav>`). Giữ link "Tiếp tục đặt xe" khi `session.bookingSelection != null`.
- Tiêu đề "Tài khoản" + câu ngắn "Thông tin này được dùng khi nhân viên giao xe cho bạn."
- Cột trái: thẻ nhỏ có avatar chữ cái đầu (lấy từ họ tên, nếu trống thì từ email), họ tên, email; dưới là menu: Thông tin cá nhân (active) · Giấy phép lái xe kèm badge trạng thái · Đơn của tôi (`/bookings`) · Đăng xuất (form POST `/logout`, chữ đỏ).
  - Badge GPLX: thêm `model.addAttribute("license", drivingLicenseService.own(principal.getName()))` trong `CustomerProfileController` (GET và cả nhánh POST lỗi validate). `null` → xám "Chưa tải lên"; `DrivingLicense.VERIFIED` → xanh lá "Đã xác minh"; `UNVERIFIED` → cam "Chờ duyệt"; `REJECTED` → đỏ "Bị từ chối".
  - Nếu GPLX chưa xác minh, hiện thêm một hộp nhắc màu cam ở đầu cột phải: "Bạn cần GPLX đã xác minh để đặt xe" + link sang `/profile/license`.
- Cột phải, thẻ "Thông tin cá nhân": form 2 cột (họ tên, số điện thoại / email chỉ đọc, ngày sinh / địa chỉ chiếm cả hàng). Nút "Lưu thay đổi" (chính) và "Hủy" (reset form) căn phải. Nút Lưu chỉ sáng lên khi form có thay đổi (JS so giá trị ban đầu).
- `successMessage` → hộp thông báo xanh ở đầu thẻ, tự ẩn sau vài giây.
- Lỗi từng trường: viền đỏ ô nhập + dòng chữ đỏ nhỏ ngay dưới ô.

## Không được làm hỏng
- Giữ nguyên form: `th:action="@{/profile}"`, `method="post"`, `th:object="${profileForm}"`, các `th:field` (`fullName`, `phone`, `birthDate`, `address`), `pattern="0[0-9]{9}"`, `maxlength`, `required`, `autocomplete`, `aria-invalid`, và các `th:errors`.
- Email vẫn là ô `readonly` lấy từ `${email}`, không đưa vào `profileForm`.
- Không đổi validation trong `ProfileForm` hay logic `CustomerProfileService`. Chỉ thêm attribute `license` vào model như trên.
- Theo AGENTS.md: không sửa `SecurityConfig`, `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Mở `/profile`, sửa và lưu thành công; nhập số điện thoại sai, bỏ trống họ tên để thấy lỗi từng trường.
- Khách chưa có GPLX / chờ duyệt / đã xác minh / bị từ chối: badge và hộp nhắc đúng.
- Bấm qua lại giữa Thông tin cá nhân và Giấy phép lái xe: menu, bố cục giống nhau.
- Xem ở độ rộng 390px. Chạy test của package auth nếu có.
