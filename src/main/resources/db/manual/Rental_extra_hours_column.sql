-- 16/12/2026: đổi cách tính tiền thuê sang "ngày + giờ lẻ", thuê tối thiểu 6 giờ (theo yêu cầu GVHD).
-- SoNgayThue giờ là số ngày đủ 24 giờ, SoGioLe là số giờ lẻ 0–23. Tiền thuê = DonGiaNgay × (SoNgayThue × 24 + SoGioLe) ÷ 24.
-- Đơn cũ nhận SoGioLe = 0 nên vẫn hiển thị đúng số ngày đã chốt.

-- Bước 1: ĐÃ CHẠY trên WAMP, không chạy lại. Kiểm tra: SHOW COLUMNS FROM don_thue_xe LIKE 'SoGioLe';
ALTER TABLE don_thue_xe ADD COLUMN SoGioLe INT NOT NULL DEFAULT 0 AFTER SoNgayThue;

-- Bước 2: ĐÃ CHẠY trên WAMP ngày 16/12/2026, không chạy lại. Ràng buộc cũ CHECK (SoNgayThue > 0) chặn đơn 6–23 giờ (SoNgayThue = 0).
-- Đơn cũ đều có SoNgayThue >= 1, SoGioLe = 0 nên thỏa ràng buộc mới.
ALTER TABLE don_thue_xe
    DROP CHECK ck_DON_THUE_XE_2,
    ADD CONSTRAINT ck_DON_THUE_XE_2 CHECK (SoNgayThue >= 0 AND SoGioLe BETWEEN 0 AND 23 AND SoNgayThue * 24 + SoGioLe >= 6);
