# PLAN: Xác minh GPLX tại trạm khi giao xe (góp ý GVHD)

> Kế hoạch nghiệp vụ + chỗ sửa code/báo cáo. Đọc trên code máy Triết ngày 16/12/2026.
> Đã chốt hết Q1–Q3 ngày 16/12. Prompt cho CLI: PROMPT_Xac_Minh_GPLX_Tai_Tram.md

## 1. Yêu cầu của cô

1. Khách **không cần cập nhật GPLX trên web** vẫn đặt được xe. Đến trạm nhận xe, khách trình GPLX cho nhân viên xác minh (lý do: bảo mật thông tin, khách không muốn tải ảnh GPLX lên).
2. Nếu GPLX **đã được xác minh** rồi thì không cần trình lại với Staff.
3. **Phiếu nhận xe** (màn hình giao xe của Staff) phải hiện GPLX đã xác minh hay chưa. Nếu chưa: bắt Staff kiểm tra khách, **không cho giao xe khi chưa xác minh tại trạm**.

## 2. Hiện trạng code (khác yêu cầu ở đâu)

| Chỗ | Đang làm | Vấn đề |
|---|---|---|
| `BookingService.eligibility(...)` (dòng ~318) | Chặn đặt xe nếu chưa khai GPLX / chưa xác minh / sai hạng / hết hạn trước ngày trả | Trái yêu cầu 1: khách chưa khai GPLX không đặt được |
| `BookingService.quote()` + `create()` | Gọi `eligibility`, `create()` ném lỗi nếu có | Như trên |
| `user/booking-confirm.html` | `canBook` = `eligibilityError == null`, hiện lỗi + nút "Hồ sơ GPLX" | Phải đổi thành **lưu ý**, không khóa nút |
| `LicenseReminderAdvice` | Nhắc "cần khai GPLX và được xác minh trước khi xác nhận đơn" | Sai câu chữ sau khi đổi |
| `StaffPickupService.validateConfirm` (dòng ~342) | Gọi lại `BookingService.eligibility` → không cho giao khi GPLX chưa xác minh | **Đúng với yêu cầu 3**, giữ chặn ở server. Nhưng thông báo lỗi đang hướng khách ("Vui lòng khai GPLX…"), cần thông báo cho Staff |
| `PickupRentalDTO` + `staff/pickup.html` | Không có thông tin GPLX nào | Thiếu yêu cầu 3 |
| `DrivingLicenseService.verify` | Staff/Admin duyệt hồ sơ khách **đã tải lên web** (so `expectedImage`, đẩy ảnh lên Cloudinary) | Không có luồng xác minh cho khách **chưa khai gì** trên web |
| Bảng `giay_phep_lai_xe` | `SoGPLX`, `HangGPLX`, `NgayCap`, `NgayHetHan`, `AnhGPLX` đều NOT NULL | Xác minh tại trạm không có ảnh thì không lưu được (xem câu hỏi Q1) |

## 3. Nghiệp vụ mới (đề xuất)

### 3.1 Đặt xe
- Điều kiện bắt buộc khi đặt: đăng nhập Customer + có **số điện thoại** (giữ như cũ).
- GPLX **không còn là điều kiện đặt xe**, trừ 1 trường hợp: GPLX **đã xác minh** nhưng **hết hạn trước giờ trả** → vẫn chặn, vì biết chắc không giao được. (đã chốt Q3)
- Các trường hợp còn lại (chưa khai / Chưa xác minh / Từ chối) → cho đặt, trang xác nhận + email/thông báo ghi rõ: *"Bạn cần mang GPLX hạng B bản gốc đến trạm để nhân viên xác minh trước khi nhận xe."*

### 3.2 Trạng thái GPLX hiển thị trên phiếu nhận xe
Tính từ GPLX hiện hành + `rental.endAt`, chỉ 2 nhóm:

| Nhãn trên phiếu | Điều kiện | Staff làm gì |
|---|---|---|
| ✅ **Đã xác minh** (ngày, người xác minh, hết hạn dd/MM/yyyy) | `Đã xác minh` + hạng B + hết hạn ≥ ngày trả | Không cần khách trình GPLX → giao xe bình thường |
| ⚠️ **Chưa xác minh – phải kiểm tra tại trạm** | Chưa khai / `Chưa xác minh` / `Từ chối` / hết hạn trước ngày trả | Nút Giao xe bị khóa. Hiện khối "Xác minh GPLX tại trạm" |

Lưu ý BR11 hiện ghi "Staff kiểm tra lại GPLX ở mỗi lần giao xe" → **trái** yêu cầu 2, phải sửa (mục 5).

### 3.3 Xác minh GPLX tại trạm (trong phiếu nhận xe)
1. Khách trình GPLX bản gốc.
2. Staff đối chiếu họ tên với hồ sơ khách, hạng B, ngày hết hạn ≥ ngày trả.
3. Hai trường hợp:
   - **Khách đã khai trên web (Chưa xác minh/Từ chối cũ)**: Staff xem số GPLX + ảnh đã khai, đối chiếu bản gốc → bấm *Đạt* / *Không đạt*. Dùng lại logic `DrivingLicenseService.verify`.
   - **Khách chưa khai gì**: Staff nhập số GPLX, ngày cấp, ngày hết hạn (hạng mặc định B). Ảnh: không lưu ảnh (đã chốt Q1).
4. Đạt → lưu `Đã xác minh`, `NgayXacMinh`, `MaNVXacMinh` = Staff đang giao. Mở khóa nút Giao xe. Lần thuê sau khách không cần trình lại (miễn còn hạn).
5. Không đạt (không mang, không khớp, không hạng B, hết hạn trước ngày trả) → không giao xe, xử lý đơn: hủy đơn theo BR46, không hoàn tiền (đã chốt Q2).

### 3.4 Quy tắc phụ (giữ nguyên, ghi lại cho rõ)
- Số GPLX nhập tại trạm vẫn kiểm tra trùng (BR08). Trùng với khách khác → không lưu, báo Staff.
- Khách đổi GPLX trên web sau khi đã xác minh → về `Chưa xác minh` (BR09) → lần nhận xe tới phải trình lại.
- Server vẫn chặn giao xe ở `validateConfirm` (không chỉ khóa nút trên giao diện).

## 4. Chỗ sửa trong code (thứ tự cho Claude CLI)

**Bước 1 – Tách điều kiện đặt xe và điều kiện giao xe** (`rental/services/BookingService.java`)
- Tách `eligibility(...)` thành:
  - `bookingEligibility(customer, license, end)`: chỉ kiểm tra số điện thoại (+ chặn GPLX đã xác minh mà hết hạn trước ngày trả nếu Q3 = chặn).
  - `pickupLicenseError(license, end)`: logic cũ (có GPLX, hạng B, Đã xác minh, còn hạn đến ngày trả), thông báo viết cho Staff, vd "GPLX của khách chưa được xác minh tại trạm. Vui lòng kiểm tra GPLX bản gốc trước khi giao xe."
- `quote()` và `create()` dùng `bookingEligibility`. Giữ thứ tự khóa khách → GPLX → xe như cũ.
- `BookingQuote`: thêm cờ `licenseCheckAtStation` (boolean) để trang xác nhận hiện lưu ý.

**Bước 2 – Giao diện khách**
- `user/booking-confirm.html`: `canBook` không phụ thuộc GPLX nữa; thêm khung lưu ý vàng khi `licenseCheckAtStation`.
- `LicenseReminderAdvice`: đổi câu nhắc thành gợi ý ("Bạn có thể khai GPLX trước để nhận xe nhanh hơn, hoặc trình GPLX bản gốc tại trạm").
- (Nếu có) chi tiết đơn của khách `user/bookings.html`/trang chờ: hiện "Cần trình GPLX tại trạm".

**Bước 3 – Phiếu nhận xe hiện trạng thái GPLX**
- `rental/repositories/RentalRepository.findPickupDetail` / `searchPickup`: lấy kèm GPLX của khách (query riêng `DrivingLicenseRepository.findByCustomer_CustomerId` cũng được, tránh N+1 ở danh sách bằng 1 query `customerId in (...)`).
- `rental/dtos/PickupRentalDTO`: thêm `licenseVerified` (boolean), `licenseStatusText`, `licenseNumberMasked` (vd `******1234` – bảo mật), `licenseExpiry`, `licenseVerifiedAt`, `licenseVerifiedBy`, `licenseId`, `hasLicenseImage`. Tính `licenseVerified` bằng chính `pickupLicenseError(...) == null` để giao diện và server cùng một luật.
- `templates/staff/pickup.html`:
  - Bảng danh sách: thêm cột **GPLX** (badge xanh "Đã xác minh" / vàng "Cần kiểm tra").
  - Chi tiết: thêm mục **Driving License** trên Customer Information.
  - Nút Confirm / Confirm Pickup: `disabled` khi `!licenseVerified`, kèm dòng nhắc.

**Bước 4 – Xác minh tại trạm**
- `license/services/DrivingLicenseService`: thêm `verifyAtStation(staffEmail, rentalId, form)`:
  - Khóa theo thứ tự khách → GPLX như luồng đặt xe.
  - Đơn phải BOOKED, thuộc khách đó.
  - Chưa có GPLX → tạo mới từ form (số, ngày cấp, ngày hết hạn, hạng B); có rồi → đối chiếu, có thể cho Staff sửa số/ngày nếu khác bản gốc.
  - Kiểm tra trùng số, hạng B, hết hạn ≥ `rental.endAt`.
  - Lưu `Đã xác minh`, `NgayXacMinh`, `MaNVXacMinh`, `MaTKXacMinh`.
  - Ghi lịch sử đơn `STAFF_LICENSE_VERIFIED` (dùng `saveHistory` của `StaffPickupService` hoặc gọi từ đó).
- `rental/controllers/StaffPickupController.handleAction`: thêm `case "verify-license"` (và `"license-failed"` nếu Q2 cần thao tác riêng).
- `templates/staff/pickup.html`: form "Xác minh GPLX tại trạm" chỉ hiện khi `!licenseVerified && r.booked`.
- `rental/services/StaffPickupService.validateConfirm`: đổi sang `pickupLicenseError(...)` (giữ chặn server).
- `DrivingLicenseService.image()` / trang `staff/license-detail`, `user/license`: xử lý `imagePath == null` (nếu Q1 = không lưu ảnh), tránh NullPointerException.

**Bước 5 – CSDL** (file `db/manual/License_verify_at_station.sql`, chạy tay trên WAMP, backup trước như lần trước)
- Nếu Q1 = không lưu ảnh: `ALTER TABLE giay_phep_lai_xe MODIFY AnhGPLX VARCHAR(2048) NULL;` + bỏ `nullable = false` ở `DrivingLicense.imagePath`.
- (Tùy chọn) cột `NoiXacMinh` VARCHAR(20) `WEB`/`TAI_TRAM` để báo cáo phân biệt. Không bắt buộc.

**Bước 6 – Test**
- Đặt xe khi chưa khai GPLX → tạo được đơn.
- Giao xe khi GPLX chưa xác minh → server từ chối (kể cả gọi thẳng POST).
- Xác minh tại trạm (chưa khai / đã khai) → giao được; lần thuê sau không cần xác minh lại.
- Số GPLX trùng khách khác → báo lỗi, không lưu.
- GPLX hết hạn trước ngày trả → không xác minh được.

## 5. Chỗ sửa trong báo cáo (file docx)
- **2.4.3.1 Tìm kiếm và đặt xe**: bước 8 đổi thành "kiểm tra số điện thoại; nếu chưa có GPLX đã xác minh thì thông báo khách phải trình GPLX tại trạm". Ngoại lệ "Khách chưa khai báo GPLX… không cho tạo đơn" → sửa.
- **2.4.3.2 Quản lý khách hàng**: bước 6 ghi "không bắt buộc"; bước 9–11 đã đúng ý (xác minh khi đến nhận xe), thêm "nếu đã xác minh thì không cần trình lại".
- **2.4.3.4 Quy trình giao xe**: bước 3 tách nhánh: đã xác minh → bỏ qua; chưa → Staff xác minh tại trạm trên phiếu nhận xe.
- **BR10**: giữ (xác minh tại trạm hoặc trên hệ thống). Thêm: khách có thể không khai trên web.
- **BR11**: sửa thành "Chỉ giao xe khi GPLX đã xác minh và còn hạn đến hết thời gian thuê. GPLX đã xác minh thì không cần trình lại; chưa xác minh thì Staff phải xác minh tại trạm trước khi giao."
- **BR12**: "Customer không được đặt xe" → sửa theo Q3.
- **BR mới** (vd BR12a): Phiếu nhận xe hiển thị trạng thái xác minh GPLX; hệ thống khóa thao tác giao xe khi chưa xác minh.
- **BR46**: sửa theo Q2.
- **Use case Đặt xe** (bảng 3-x): Pre-condition 2, bước 4, A2.
- **Use case Giao xe** (Bảng 3-23): Pre-condition 3, bước 4 (thêm nhánh xác minh tại trạm), A2.
- **Bảng 3-4 GIAY_PHEP_LAI_XE**: `AnhGPLX` bỏ dấu M (nếu Q1 = không lưu ảnh); diễn giải `MaNVXacMinh` thêm "nhân viên xác minh trên hệ thống hoặc tại trạm".
- Sơ đồ: Hình 2-1, 2-2, 2-4 (drawio) thêm nhánh "GPLX đã xác minh?".

## 6. Câu hỏi chờ Triết chốt
- **Q1 – ĐÃ CHỐT (16/12): lưu số + ngày, không lưu ảnh, AnhGPLX cho phép NULL.** Đề xuất cũ: lưu số GPLX, hạng, ngày cấp, ngày hết hạn, **không chụp ảnh** (đúng ý bảo mật; `AnhGPLX` cho phép NULL). Phương án khác: Staff chụp ảnh lưu Cloudinary như duyệt online; hoặc không lưu gì, chỉ tick "đã đối chiếu" cho riêng đơn đó (khi đó lần sau phải trình lại, trái yêu cầu 2).
- **Q2 – ĐÃ CHỐT (16/12): đồng ý giữ BR46 (hủy, không hoàn) + nút "Từ chối giao do GPLX".** Nội dung gốc: BR46 hiện tại: đơn Cancelled, **không hoàn tiền**. Đề xuất giữ BR46 và mở rộng cho "không mang GPLX / không khớp / không hạng B". Cần thêm nút "Từ chối giao do GPLX" trên phiếu (hiện code chưa có, chỉ có No-show).
- **Q3 – ĐÃ CHỐT (16/12): vẫn chặn đặt xe.** Nội dung gốc: Đề xuất vẫn chặn đặt xe (biết chắc không giao được). Phương án khác: bỏ chặn, cho khách đặt rồi trình GPLX mới (đã gia hạn) tại trạm.
