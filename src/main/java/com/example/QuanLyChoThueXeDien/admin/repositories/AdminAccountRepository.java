package com.example.QuanLyChoThueXeDien.admin.repositories;

import static com.example.QuanLyChoThueXeDien.auth.entities.AccountStatus.*;

import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
@RequiredArgsConstructor
public class AdminAccountRepository {
    private final NamedParameterJdbcTemplate db;

    public static final Map<String,String> ROLES = Map.of("CUSTOMER","Khách hàng","STAFF","Nhân viên","ADMIN","Quản trị viên");

    private static final String SELECT = """
        SELECT a.MaTK,a.Email,a.VaiTro,a.TrangThai,a.NgayTao,COALESCE(k.HoTen,n.HoTen) HoTen,
            COALESCE(k.SoDienThoai,n.SoDienThoai) SoDienThoai,t.TenTram,n.TrangThaiLamViec
        FROM tai_khoan a LEFT JOIN khach_hang k ON k.MaTK=a.MaTK LEFT JOIN nhan_vien n ON n.MaTK=a.MaTK
        LEFT JOIN tram_xe t ON t.MaTram=n.MaTram
        """;

    // shortcut: chưa phân trang, đủ cho số tài khoản của luận văn; thêm LIMIT/OFFSET như AdminRentalRepository khi danh sách lớn.
    public List<Map<String,Object>> search(String role,String status,String keyword) {
        if((!role.isEmpty() && !ROLES.containsKey(role)) || (!status.isEmpty() && !Set.of(ACTIVE,INACTIVE).contains(status)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Bộ lọc không hợp lệ");
        var params=new HashMap<String,Object>();
        String where=" WHERE 1=1";
        if(!role.isEmpty()) { params.put("role",role); where+=" AND a.VaiTro=:role"; }
        if(!status.isEmpty()) { params.put("status",status); where+=" AND a.TrangThai=:status"; }
        if(!keyword.isBlank()) {
            params.put("q",keyword.trim());
            where+=" AND (LOCATE(:q,a.Email)>0 OR LOCATE(:q,COALESCE(k.HoTen,n.HoTen))>0 OR LOCATE(:q,COALESCE(k.SoDienThoai,n.SoDienThoai))>0)";
        }
        return db.queryForList(SELECT+where+" ORDER BY a.MaTK DESC",params);
    }

    public Map<String,Object> account(int id) {
        return db.queryForList(SELECT+" WHERE a.MaTK=:id",Map.of("id",id)).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Tài khoản không tồn tại"));
    }

    public int countOpenRentals(int accountId) {
        return db.queryForObject("""
            SELECT COUNT(*) FROM don_thue_xe d JOIN khach_hang k ON k.MaKH=d.MaKH
            WHERE k.MaTK=:id AND d.TrangThaiDon IN ('PENDING_PAYMENT','CHỜ THANH TOÁN','BOOKED','RENTED')
            """,Map.of("id",accountId),Integer.class);
    }

    public List<String> lockActiveAdminEmails() {
        return db.queryForList("SELECT Email FROM tai_khoan WHERE VaiTro='ADMIN' AND TrangThai='ACTIVE' FOR UPDATE",Map.of(),String.class);
    }

    public Optional<Map<String,Object>> lockAccount(int id) {
        return db.queryForList("SELECT MaTK,Email,VaiTro,TrangThai FROM tai_khoan WHERE MaTK=:id FOR UPDATE",Map.of("id",id)).stream().findFirst();
    }

    public void updateStatus(int id,String status,LocalDateTime now) {
        db.update("UPDATE tai_khoan SET TrangThai=:status,updatedAt=:now WHERE MaTK=:id",Map.of("id",id,"status",status,"now",now));
    }

    public void insertLockNotification(int id,String reason,LocalDateTime now) {
        db.update("INSERT INTO thong_bao(MaTKNhan,TieuDe,NoiDung,ThoiGianGui) VALUES(:id,'Tài khoản bị khóa',:reason,:now)",
            Map.of("id",id,"reason",reason,"now",now));
    }
}
