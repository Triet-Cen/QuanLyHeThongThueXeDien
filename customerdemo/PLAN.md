# Plan làm lại giao diện Customer (bản demo)

Thư mục `customerdemo/` chứa giao diện demo tĩnh (HTML + CSS + JS thuần), **không đụng vào code đang chạy**.
Mở trực tiếp `customerdemo/index.html` bằng trình duyệt để xem. Ảnh xe lấy từ `src/main/resources/static/images/vehicles/`.
Dữ liệu trên trang là dữ liệu mẫu.

## 1. Vì sao giao diện hiện tại trông "hơi xấu"
- Nhiều lớp hiệu ứng cùng lúc: glass card, nền gradient, chữ eyebrow viết hoa ở mọi section, nên trang trông giống template quảng cáo.
- Màu chưa có vai trò rõ ràng: teal được dùng cho cả nút chính, chữ nhỏ, gạch chân, trạng thái.
- Câu chữ dài, mang tính "marketing" (vd: "Điện hóa mọi hành trình"), trong khi người thuê chỉ cần biết: xe nào, ở đâu, bao nhiêu tiền, còn lịch không.
- Các trang sau đăng nhập (`bookings.html`, `booking-pending.html`) gần như chưa có style: navbar khác trang chủ, trạng thái là chữ thô (`RENTED`, `BOOKED`), danh sách `<dl>` dài một cột.
- Mỗi trang tự viết navbar riêng nên menu không giống nhau giữa các trang.

## 2. Hướng thiết kế mới: "gọn, sáng, giống app thật"
| Thành phần | Quy ước |
|---|---|
| Nền | Trắng ngà `#f7f7f4`, thẻ trắng, viền mảnh `#e5e5df`, bóng rất nhẹ |
| Màu nhấn | Một màu xanh lá đậm `#0f7a5a` chỉ cho nút chính, link và trạng thái tích cực |
| Trạng thái | Badge nhỏ có màu: xanh (Đã đặt / Hoàn tất), cam (Chờ thanh toán), xanh dương (Đang thuê), xám (Đã hủy) |
| Chữ | Font Be Vietnam Pro (hỗ trợ tiếng Việt tốt), cỡ chữ 15–16px, tiêu đề đậm nhưng không quá to |
| Bo góc | 12px cho thẻ, 999px cho chip lọc |
| Câu chữ | Ngắn, nói như nhân viên trạm: "Nhận xe lúc 08:00, 12/12 tại Trạm Quận 7" |

## 3. Danh sách trang demo
| File demo | Thay cho template | Điểm mới |
|---|---|---|
| `index.html` | `home.html` | Hero gọn có thanh tìm xe nằm ngay trên đầu, xe nổi bật kèm giá, 3 bước thuê, footer |
| `mau-xe.html` | `home.html?view=vehicles` | Chip lọc theo loại xe, sắp xếp theo giá, thẻ xe hiện giá/ngày, số chỗ, quãng đường |
| `chi-tiet-xe.html` | `user/model-detail.html` | Ảnh lớn + thông số dạng lưới, khung giá dính bên phải, danh sách xe theo trạm có mức pin |
| `dat-xe.html` | `user/booking-confirm.html`, `booking-pending.html`, `payment-invoice.html` | Thanh tiến trình 3 bước, tóm tắt đơn, đồng hồ đếm ngược giữ lịch 15 phút, nút VNPay |
| `don-cua-toi.html` | `user/bookings.html` | Tab theo trạng thái, badge màu, thẻ đơn có ảnh xe, nút hành động đúng theo trạng thái |
| `ho-so.html` | `user/profile.html`, `user/license.html` | Menu tài khoản bên trái, form 2 cột, thẻ trạng thái GPLX (chờ duyệt / đã xác minh) |

File dùng chung: `demo.css` (toàn bộ style), `demo.js` (chip lọc, tab, đếm ngược).

## 4. Cách đưa vào Thymeleaf sau khi chốt
1. Chép `demo.css` thành `static/css/customer-v2.css`.
2. Tách header/footer thành fragment `templates/user/fragment/layout.html` (`th:fragment="header"`, `"footer"`), mọi trang customer dùng `th:replace`, để menu đồng nhất.
3. Làm từng trang một theo bảng trên: giữ nguyên `th:field`, `th:action`, tên biến model, chỉ đổi phần HTML/class. Ưu tiên: `bookings.html` → `booking-pending.html` → `home.html` → `model-detail.html` → `profile.html`.
4. Chuyển trạng thái thành badge bằng `th:switch` (hoặc một fragment `status-badge(status)`), không in chuỗi thô.
5. Sau mỗi trang: chạy app, kiểm tra trên màn hình rộng và điện thoại (DevTools 390px).
