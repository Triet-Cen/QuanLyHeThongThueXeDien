-- Chạy tay SAU Vehicle_model_image.sql. Nguồn và giấy phép ảnh: docs/NGUON_ANH_MAU_XE.md.

-- BYD Dolphin
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-dolphin-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'BYD Dolphin'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-dolphin-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-dolphin-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'BYD Dolphin'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-dolphin-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-dolphin-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'BYD Dolphin'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-dolphin-interior.jpg');

-- VF 5
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf5-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'VF 5'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf5-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf5-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'VF 5'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf5-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf5-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'VF 5'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf5-interior.jpg');

-- VF 6
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf6-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'VF 6'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf6-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf6-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'VF 6'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf6-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf6-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'VF 6'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf6-interior.jpg');

-- VF 8
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf8-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'VF 8'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf8-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf8-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'VF 8'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf8-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/vinfast-vf8-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'VF 8'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/vinfast-vf8-interior.jpg');

-- BYD ATTO 3
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-atto-3-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'BYD ATTO 3'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-atto-3-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-atto-3-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'BYD ATTO 3'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-atto-3-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-atto-3-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'BYD ATTO 3'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-atto-3-interior.jpg');

-- BYD SEAL
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-seal-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'BYD SEAL'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-seal-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-seal-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'BYD SEAL'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-seal-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-seal-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'BYD SEAL'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-seal-interior.jpg');

-- BYD M6
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-m6-front.jpg', 'FRONT' FROM mau_xe WHERE TenMauXe = 'BYD M6'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-m6-front.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-m6-back.jpg', 'BACK' FROM mau_xe WHERE TenMauXe = 'BYD M6'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-m6-back.jpg');
INSERT INTO hinh_anh_mau_xe (MaMauXe, DuongDan, LoaiHinhAnh)
SELECT MaMauXe, '/images/vehicles/byd-m6-interior.jpg', 'INTERIOR' FROM mau_xe WHERE TenMauXe = 'BYD M6'
  AND NOT EXISTS (SELECT 1 FROM hinh_anh_mau_xe h WHERE h.MaMauXe = mau_xe.MaMauXe AND h.DuongDan = '/images/vehicles/byd-m6-interior.jpg');

-- Đồng bộ ảnh đại diện cho mẫu đã có ảnh FRONT.
UPDATE mau_xe m
JOIN (SELECT MaMauXe, MIN(MaHinhAnh) AS MaHinhAnh FROM hinh_anh_mau_xe
      WHERE LoaiHinhAnh = 'FRONT' GROUP BY MaMauXe) f ON f.MaMauXe = m.MaMauXe
JOIN hinh_anh_mau_xe h ON h.MaHinhAnh = f.MaHinhAnh
SET m.HinhAnh = h.DuongDan;
