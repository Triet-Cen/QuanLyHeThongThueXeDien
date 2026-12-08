package com.example.QuanLyChoThueXeDien.returning.repositories;

import com.example.QuanLyChoThueXeDien.payment.dtos.PaymentFee;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Ghi/đọc sự cố và phí phát sinh khi trả xe. JdbcTemplate giống PaymentRepository,
    dùng chung literal UNPAID/PAID với luồng thanh toán. */
@Repository
@RequiredArgsConstructor
public class ExtraFeeRepository {
    private final JdbcTemplate db;

    // Lập sự cố khi xe hư hỏng; trả về MaSuCo để gắn vào phí và phiếu bảo trì.
    public int insertIncident(int vehicleId, int rentalId, int staffId, LocalDateTime at,
                              String description, String severity, String imageFolder) {
        var keys = new GeneratedKeyHolder();
        db.update(connection -> {
            var s = connection.prepareStatement("""
                INSERT INTO bao_cao_su_co(MaXe,MaDonThue,MaNVLap,ThoiGianPhatHien,MoTaSuCo,MucDo,HinhAnhMinhChung,TrangThaiXuLy)
                VALUES(?,?,?,?,?,?,?,'OPEN')
                """, Statement.RETURN_GENERATED_KEYS);
            s.setInt(1, vehicleId); s.setInt(2, rentalId); s.setInt(3, staffId);
            s.setObject(4, at); s.setString(5, description); s.setString(6, severity);
            s.setString(7, imageFolder);
            return s;
        }, keys);
        return Objects.requireNonNull(keys.getKey()).intValue();
    }

    // Chỉ lưu khoản > 0, trạng thái UNPAID; incidentId null với phí trễ.
    public void insertFee(int rentalId, Integer incidentId, String type, BigDecimal amount,
                          String reason, LocalDateTime at) {
        db.update("""
            INSERT INTO phi_phat_sinh(MaDonThue,MaSuCo,LoaiPhi,SoTien,LyDo,NgayGhiNhan,TrangThaiThanhToan)
            VALUES(?,?,?,?,?,?,'UNPAID')
            """, rentalId, incidentId, type, amount, reason, at);
    }

    // Đọc để hiển thị, không FOR UPDATE.
    public List<PaymentFee> findByRental(int rentalId) {
        return db.query("""
            SELECT MaPhi,SoTien,LoaiPhi,LyDo,TrangThaiThanhToan FROM phi_phat_sinh
            WHERE MaDonThue=? ORDER BY MaPhi
            """, (r, i) -> new PaymentFee(r.getInt(1), r.getBigDecimal(2), r.getString(3),
                r.getString(4), r.getString(5)), rentalId);
    }

    public boolean hasUnpaid(int rentalId) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM phi_phat_sinh WHERE MaDonThue=?
              AND TrangThaiThanhToan IN ('UNPAID','CHƯA THANH TOÁN'))
            """, Boolean.class, rentalId));
    }

    public Optional<Integer> findIncidentId(int rentalId) {
        List<Integer> ids = db.queryForList(
            "SELECT MaSuCo FROM bao_cao_su_co WHERE MaDonThue=? ORDER BY MaSuCo DESC LIMIT 1",
            Integer.class, rentalId);
        return ids.isEmpty() ? Optional.empty() : Optional.of(ids.get(0));
    }
}
