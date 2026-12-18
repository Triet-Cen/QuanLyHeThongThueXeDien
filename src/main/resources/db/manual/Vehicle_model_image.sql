-- Chạy tay một lần trước khi chạy app (chạy lại sẽ chèn trùng dữ liệu mẫu).
CREATE TABLE IF NOT EXISTS `hinh_anh_mau_xe` (
  `MaHinhAnh` INT NOT NULL AUTO_INCREMENT COMMENT 'Mã định danh hình ảnh.',
  `MaMauXe` INT NOT NULL COMMENT 'Khóa ngoại tham chiếu bảng MAU_XE.',
  `DuongDan` VARCHAR(2048) NOT NULL COMMENT 'Đường dẫn ảnh: /images/models/... (upload) hoặc /images/vehicles/... (ảnh tĩnh).',
  `LoaiHinhAnh` VARCHAR(20) NOT NULL COMMENT 'FRONT, BACK hoặc INTERIOR.',
  PRIMARY KEY (`MaHinhAnh`),
  KEY `ix_HINH_ANH_MAU_XE_MaMauXe` (`MaMauXe`),
  CONSTRAINT `fk_HINH_ANH_MAU_XE_MaMauXe` FOREIGN KEY (`MaMauXe`) REFERENCES `mau_xe` (`MaMauXe`)
    ON UPDATE RESTRICT ON DELETE RESTRICT,
  CONSTRAINT `ck_HINH_ANH_MAU_XE_1` CHECK (`LoaiHinhAnh` IN ('FRONT','BACK','INTERIOR'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Dữ liệu mẫu (tùy chọn): gắn ảnh tĩnh có sẵn cho các mẫu trùng tên.
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-dolphin.png', 'FRONT' FROM mau_xe WHERE TenMauXe = 'BYD Dolphin';
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf5.png', 'FRONT' FROM mau_xe WHERE TenMauXe = 'VF 5';
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf6.png', 'FRONT' FROM mau_xe WHERE TenMauXe = 'VF 6';
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf8.png', 'FRONT' FROM mau_xe WHERE TenMauXe = 'VF 8';

-- Đồng bộ ảnh đại diện cho mẫu đã có ảnh FRONT.
UPDATE mau_xe m
JOIN (SELECT MaMauXe, MIN(MaHinhAnh) AS MaHinhAnh FROM hinh_anh_mau_xe
      WHERE LoaiHinhAnh = 'FRONT' GROUP BY MaMauXe) f ON f.MaMauXe = m.MaMauXe
JOIN hinh_anh_mau_xe h ON h.MaHinhAnh = f.MaHinhAnh
SET m.HinhAnh = h.DuongDan;
