-- Thêm cột PhuongThucThanhToan vào GIAO_DICH_THANH_TOAN theo Bảng 3-12 (Varchar(255), bắt buộc).
-- Code hiện tại chưa ghi cột này khi INSERT, nên đặt DEFAULT 'VNPAY' để luồng VNPay vẫn chạy
-- và các dòng cũ (đều là giao dịch VNPay) tự nhận giá trị 'VNPAY'. Tiền mặt dùng giá trị 'CASH'.
-- Chạy một lần, sau khi backup bảng. Kiểm tra trước: SHOW COLUMNS FROM giao_dich_thanh_toan LIKE 'PhuongThucThanhToan';

ALTER TABLE giao_dich_thanh_toan
    ADD COLUMN PhuongThucThanhToan VARCHAR(255) COLLATE utf8mb4_unicode_ci NOT NULL DEFAULT 'VNPAY'
        COMMENT 'Phương thức thanh toán: VNPAY hoặc tiền mặt (CASH).'
        AFTER TrangThaiGD;

-- Hoàn tác (chỉ khi cần):
-- ALTER TABLE giao_dich_thanh_toan DROP COLUMN PhuongThucThanhToan;
