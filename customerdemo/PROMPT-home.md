# Prompt cho Claude CLI: đổi giao diện trang chủ khách hàng

Đổi giao diện trang chủ khách hàng (`templates/home.html`, cả chế độ `?view=vehicles`) theo bản demo trong thư mục `customerdemo/`.
Mẫu đích: `customerdemo/index.html` (trang chủ) và `customerdemo/mau-xe.html` (danh sách mẫu xe), style trong `customerdemo/demo.css`, slideshow trong `customerdemo/demo.js`. Đọc `customerdemo/PLAN.md` trước.

## Việc cần làm
1. Tạo `static/css/customer-v2.css` từ `customerdemo/demo.css`. Bỏ khối `.demo-bar` (chỉ dùng cho demo).
2. Tạo `static/js/home-slider.js` từ phần slideshow (`[data-slider]`) trong `customerdemo/demo.js`.
3. Sửa `home.html` theo bố cục demo: header, hero + slideshow ảnh xe (ảnh lấy từ `/images/vehicles/`), thanh tìm xe, xe nổi bật, 3 bước thuê, footer. `home.html` chỉ dùng `customer-v2.css`, không dùng `customer.css`/`home.css` nữa.
4. Dữ liệu mẫu trong demo phải thay bằng dữ liệu thật từ model (`vehicleModels`, `dailyRates`, `stations`, `categories`, `searchModels`, `searchResults`...). Không để giá hay tên xe cứng.

## Không được làm hỏng
- Giữ nguyên `th:object="${searchForm}"`, `th:action="@{/vehicles#vehicle-search}"`, các `th:field` (`stationId`, `startAt`, `endAt`, `categoryId`, `modelId`), phần hiện lỗi `#fields`, và toàn bộ khối kết quả tìm kiếm (`searchAttempted`, `searchSucceeded`, `priceError`, link `selectVehicleId`...).
- Giữ `sec:authorize` của menu (STAFF, CUSTOMER, anonymous, form đăng xuất POST `/logout`).
- `home.html` đang chứa 2 fragment `customer-navigation(cataloguePage, searchAttempted)` và `customer-footer(cataloguePage)` mà `user/model-detail.html` dùng qua `th:replace`. Giữ nguyên tên và tham số của 2 fragment này. Sau khi đổi, mở `model-detail.html` kiểm tra không vỡ (nếu vỡ do thiếu CSS, thêm `customer-v2.css` cho trang đó).
- `static/js/vehicle-search.js` đang dựa vào: `.home-page .vehicle-search-form`, `#categoryId`, `#modelId` (option có `data-category`), `.ev-home #vehicle-list`, `.ev-vehicle-filters`, nút `[data-vehicle-category]`, thẻ `.vehicle-card[data-category-id]`, `.ev-catalog-status`, `.ev-filter-empty`, `data-item-label`. Giữ các class/id/data này trên phần tử tương ứng (có thể thêm class mới của demo bên cạnh), hoặc sửa `vehicle-search.js` cho khớp.
- Theo AGENTS.md: không sửa `SecurityConfig`, `application.properties`, `pom.xml`; không commit.

## Kiểm tra
- Chạy app, mở `/home`, `/home?view=vehicles`, thử tìm xe (có kết quả, không có kết quả, bỏ trống để ra lỗi), lọc chip loại xe, đăng nhập và đăng xuất.
- Mở một trang chi tiết mẫu xe để chắc fragment navbar/footer còn chạy.
- Xem ở độ rộng 390px (DevTools).
- Chạy `BookingSecurityTests` và các test liên quan đến home nếu có.
