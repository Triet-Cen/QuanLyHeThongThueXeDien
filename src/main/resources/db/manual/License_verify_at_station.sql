-- 2026-12-16: xác minh GPLX tại trạm không lưu ảnh (góp ý GVHD).
-- GPLX do nhân viên xác minh khi khách trình bản gốc ở trạm có AnhGPLX = NULL.
-- Dữ liệu cũ đều có ảnh nên không bị ảnh hưởng. Backup bảng trước khi chạy.
-- Kiểm tra trước: SHOW COLUMNS FROM giay_phep_lai_xe LIKE 'AnhGPLX';
-- ĐÃ CHẠY trên WAMP ngày 16/12/2026 (backup: backups/giay_phep_lai_xe_before_AnhGPLX_null_20261216.sql), không chạy lại.
ALTER TABLE giay_phep_lai_xe MODIFY AnhGPLX VARCHAR(2048) COLLATE utf8mb4_unicode_ci NULL COMMENT 'Đường dẫn ảnh giấy phép lái xe; NULL khi xác minh tại trạm không lưu ảnh.';
