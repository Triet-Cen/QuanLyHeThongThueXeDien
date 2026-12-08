-- Q2: Staff được xác nhận trả xe khi chưa có ảnh, lúc đó lưu NULL (không dùng URL giả).
-- Chạy một lần; dữ liệu biên bản cũ giữ nguyên.
ALTER TABLE bien_ban_tra_xe
    MODIFY DuongDanHinhAnh VARCHAR(2048) NULL
    COMMENT 'Thư mục ảnh trả xe trên Cloudinary (return-images/don-{id}); NULL khi Staff đã xác nhận không có ảnh.';
