# Prompt cho Claude Code: xác minh GPLX tại trạm khi giao xe

Dán toàn bộ phần dưới đường kẻ vào Claude Code (nên bật Plan mode trước: Shift+Tab).

---

Đọc AGENTS.md và CLAUDE.md trước, làm đúng quy tắc trong đó (tiếng Việt, sửa gọn, giữ kiến trúc, không đụng .env/pom/SecurityConfig/application.properties, không commit/push).

## Bối cảnh
Giảng viên hướng dẫn góp ý nghiệp vụ GPLX:
1. Khách **không cần khai GPLX trên web** vẫn đặt được xe. Khi đến trạm nhận xe, khách trình GPLX bản gốc để nhân viên xác minh (lý do bảo mật: khách không muốn tải ảnh GPLX lên).
2. GPLX **đã được xác minh** rồi thì không cần trình lại với Staff.
3. **Phiếu nhận xe** của Staff (`/staff/pickup`) phải hiện GPLX đã xác minh hay chưa. Chưa thì bắt Staff kiểm tra khách, **không cho giao xe** khi chưa xác minh tại trạm.

Hiện trạng: `BookingService.eligibility(...)` đang **chặn đặt xe** khi chưa có GPLX đã xác minh. `StaffPickupService.validateConfirm` gọi lại hàm này nên server đã chặn giao xe (giữ). `PickupRentalDTO` và `staff/pickup.html` không có thông tin GPLX. `DrivingLicenseService.verify` chỉ duyệt hồ sơ khách đã tải ảnh. Bảng `giay_phep_lai_xe.AnhGPLX` đang NOT NULL.

## Nghiệp vụ đã chốt
1. **Đặt xe**: chỉ bắt buộc đăng nhập Customer + có số điện thoại. GPLX không còn là điều kiện, **trừ** trường hợp GPLX đã xác minh nhưng hết hạn trước ngày trả → vẫn chặn với thông báo "GPLX đã xác minh của bạn hết hạn trước ngày trả xe. Vui lòng cập nhật GPLX mới." Các trường hợp chưa khai / Chưa xác minh / Từ chối → cho đặt, trang xác nhận đặt xe hiện lưu ý: "Bạn cần mang GPLX hạng B bản gốc đến trạm để nhân viên xác minh trước khi nhận xe."
2. **Luật "đủ điều kiện giao xe"** (một hàm dùng chung cho giao diện và server): có GPLX, hạng B, trạng thái `Đã xác minh`, ngày hết hạn ≥ ngày của `rental.endAt`. Thông báo lỗi viết cho Staff, ví dụ "GPLX của khách chưa được xác minh. Vui lòng kiểm tra GPLX bản gốc trước khi giao xe."
3. **Phiếu nhận xe** hiện:
   - Đủ điều kiện: badge xanh "Đã xác minh", kèm ngày xác minh, người xác minh, ngày hết hạn. Không cần khách trình GPLX.
   - Không đủ: badge vàng "Cần kiểm tra tại trạm" + lý do (chưa khai / chờ xác minh / từ chối / hết hạn trước ngày trả). Nút Confirm/Confirm Pickup bị `disabled`, server vẫn chặn.
   - Số GPLX hiển thị **che bớt** (vd `********1234`), chỉ hiện đầy đủ trong form xác minh.
4. **Xác minh tại trạm** (form trong phiếu nhận xe, chỉ hiện khi đơn BOOKED và chưa đủ điều kiện):
   - Khách chưa khai gì: Staff nhập số GPLX, ngày cấp, ngày hết hạn; hạng cố định B.
   - Khách đã khai trên web: form điền sẵn số/ngày đã khai (Staff được sửa nếu khác bản gốc), có link xem ảnh đã khai nếu có.
   - **Không lưu ảnh** khi xác minh tại trạm. Nếu GPLX cũ có ảnh mà Staff đổi số/ngày thì xóa ảnh cũ (dùng cơ chế dọn ảnh sau commit đang có trong `DrivingLicenseService`) và để `AnhGPLX = NULL`; nếu không đổi gì thì giữ ảnh.
   - Kiểm tra: số GPLX không trùng khách khác (BR08), ngày hết hạn sau ngày cấp, hết hạn ≥ ngày trả của đơn.
   - Đạt → lưu `TrangThaiXacMinh = 'Đã xác minh'`, `NgayXacMinh`, `MaNVXacMinh` (nhân viên đang thao tác), `MaTKXacMinh`; ghi lịch sử đơn `STAFF_LICENSE_VERIFIED`. Lần thuê sau không cần xác minh lại (miễn còn hạn).
5. **Từ chối giao do GPLX** (BR46): nút "Từ chối giao do GPLX" trên phiếu (chỉ khi đơn BOOKED và GPLX chưa đủ điều kiện), Staff chọn lý do: Không mang GPLX / Không khớp hồ sơ / Không phải hạng B / Hết hạn trước ngày trả, ghi chú tùy chọn. Hệ thống:
   - Đơn → `CANCELLED`, **không hoàn tiền**, không tạo yêu cầu hoàn.
   - Tính lại trạng thái xe bằng `vehicleStatuses.recalculateVehicleStatus(...)` như `markNoShow`.
   - Nếu GPLX đang lưu không hợp lệ (hết hạn/không khớp/sai hạng) thì cập nhật `Từ chối`; lý do "Không mang GPLX" thì không đổi trạng thái GPLX.
   - Ghi lịch sử `STAFF_REJECTED_LICENSE` (kèm lý do) và thông báo cho khách.
   - Có hộp xác nhận ở giao diện (thao tác không hoàn tác được). Không dùng `alert/confirm` của trình duyệt nếu trang đang dùng modal riêng; theo style đang có trong `pickup.html`.
6. Khách cập nhật GPLX trên web sau khi đã xác minh → về `Chưa xác minh` (giữ như BR09), lần nhận xe sau phải trình lại.

## DB
Chưa ALTER. Tạo file `db/manual/License_verify_at_station.sql`:
```sql
-- 2026-12-16: xác minh GPLX tại trạm không lưu ảnh (góp ý GVHD)
ALTER TABLE giay_phep_lai_xe MODIFY AnhGPLX VARCHAR(2048) NULL;
```
Báo tôi để tôi backup và chạy tay trên WAMP. Nếu repo có file SQL dump/schema chứa bảng `giay_phep_lai_xe` thì sửa theo. `DrivingLicense.imagePath` bỏ `nullable = false`.

## Chỗ cần sửa (gợi ý, tự kiểm tra lại)
1. `rental/services/BookingService.java`: tách `eligibility(...)` thành `bookingEligibility(customer, license, end)` (luật 1) và `pickupLicenseError(license, end)` (luật 2). `quote()`/`create()` dùng hàm đặt xe, giữ thứ tự khóa khách → GPLX → xe.
2. `rental/dtos/BookingQuote.java`: thêm cờ `licenseCheckAtStation`.
3. `user/booking-confirm.html`: `canBook` không phụ thuộc GPLX (trừ luật hết hạn ở trên); thêm khung lưu ý khi `licenseCheckAtStation`. Kiểm tra cả `user/booking-pending.html`, `user/bookings.html` có chỗ nào cần nhắc "trình GPLX tại trạm".
4. `license/controllers/LicenseReminderAdvice.java`: đổi câu nhắc thành gợi ý, không còn nói "phải xác minh trước khi xác nhận đơn".
5. `rental/dtos/PickupRentalDTO.java`: thêm thông tin GPLX (đủ điều kiện hay không, lý do, số đã che, ngày hết hạn, ngày + người xác minh, licenseId, có ảnh không). `licenseVerified` tính bằng `pickupLicenseError(...) == null`.
6. `rental/services/StaffPickupService.java` + `rental/repositories/RentalRepository.java`: nạp GPLX cho danh sách và chi tiết (tránh N+1 ở danh sách: một query lấy GPLX theo danh sách mã khách). `validateConfirm` đổi sang `pickupLicenseError`. Thêm `rejectForLicense(...)` theo luật 5, dùng `lockPickup` và `requireWaitingForPickup` như các hàm khác.
7. `license/services/DrivingLicenseService.java`: thêm `verifyAtStation(staffEmail, rentalId, form)` theo luật 4 (khóa khách → GPLX như luồng đặt xe; đơn phải BOOKED và đúng khách). Sửa `image()`/`ownImage()`/`staffImage()` khi `imagePath == null` (trả 404, không NullPointerException). Có thể tách form mới `StationLicenseForm` (số, ngày cấp, ngày hết hạn) thay vì dùng `DrivingLicenseForm` (đang có ảnh bắt buộc).
8. `rental/controllers/StaffPickupController.java`: thêm `case "verify-license"` và `case "reject-license"` trong `handleAction`.
9. `templates/staff/pickup.html` (+ JS liên quan nếu có): cột GPLX trong bảng danh sách, mục Driving License trong chi tiết, khóa nút giao xe, form xác minh, form từ chối.
10. `templates/staff/license-detail.html`, `admin/license/license-detail.html`, `user/license.html`: không vỡ khi GPLX không có ảnh (hiện "Xác minh tại trạm, không lưu ảnh").

## Test
- Đặt xe khi chưa khai GPLX / Chưa xác minh / Từ chối → tạo đơn được, quote có `licenseCheckAtStation = true`.
- GPLX đã xác minh nhưng hết hạn trước ngày trả → chặn đặt.
- Giao xe khi GPLX chưa đủ điều kiện → server từ chối (gọi thẳng POST `confirm`).
- `verifyAtStation`: khách chưa khai → tạo GPLX `Đã xác minh`, `AnhGPLX` NULL; khách đã khai → cập nhật đúng; số trùng khách khác → lỗi; hết hạn trước ngày trả → lỗi; đơn không BOOKED → lỗi.
- Sau khi xác minh → giao xe thành công; đơn thứ hai của cùng khách hiện "Đã xác minh".
- `rejectForLicense`: đơn → CANCELLED, không có yêu cầu hoàn, xe được tính lại trạng thái, có lịch sử.
- Chạy `./mvnw test`. Test đã fail từ trước (contextLoads cần DB, test phụ thuộc múi giờ, BookingDatabaseIT đếm cột) thì ghi rõ là có sẵn.

## Cách làm
1. Trước tiên đọc code và đưa ra kế hoạch (danh sách file + thay đổi), **chờ tôi đồng ý** rồi mới sửa.
2. Sửa xong, tóm tắt từng file đã đổi và giải thích ngắn bằng tiếng Việt để tôi hiểu và viết vào báo cáo.
3. Liệt kê các BR/mục báo cáo cần sửa theo nghiệp vụ mới: BR10, BR11 (bỏ "kiểm tra lại mỗi lần giao"), BR12, BR46, BR mới về phiếu nhận xe, mục 2.4.3.1/2.4.3.2/2.4.3.4, use case Đặt xe và Giao xe, Bảng GIAY_PHEP_LAI_XE (AnhGPLX không bắt buộc).
4. Không commit.
