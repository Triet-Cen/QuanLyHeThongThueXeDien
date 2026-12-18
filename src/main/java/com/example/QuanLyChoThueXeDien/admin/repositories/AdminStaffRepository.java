package com.example.QuanLyChoThueXeDien.admin.repositories;

import java.time.LocalDateTime;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminStaffRepository {
    private final NamedParameterJdbcTemplate db;

    private static final String SELECT = """
        SELECT n.MaNV,n.MaTK,n.MaTram,n.HoTen,n.SoDienThoai,n.TrangThaiLamViec,a.Email,a.TrangThai,a.NgayTao,t.TenTram
        FROM nhan_vien n JOIN tai_khoan a ON a.MaTK=n.MaTK JOIN tram_xe t ON t.MaTram=n.MaTram
        """;

    // shortcut: chưa phân trang, đủ cho số nhân viên của luận văn; thêm LIMIT/OFFSET như AdminRentalRepository khi danh sách lớn.
    public List<Map<String,Object>> search(String keyword,Integer stationId,String workStatus) {
        var params=new HashMap<String,Object>();
        String where=" WHERE 1=1";
        if(stationId!=null) { params.put("station",stationId); where+=" AND n.MaTram=:station"; }
        if(!workStatus.isEmpty()) { params.put("status",workStatus); where+=" AND n.TrangThaiLamViec=:status"; }
        if(!keyword.isBlank()) {
            params.put("q",keyword.trim());
            where+=" AND (LOCATE(:q,a.Email)>0 OR LOCATE(:q,n.HoTen)>0 OR LOCATE(:q,n.SoDienThoai)>0)";
        }
        return db.queryForList(SELECT+where+" ORDER BY n.MaNV DESC",params);
    }

    public Optional<Map<String,Object>> findById(int id) {
        return db.queryForList(SELECT+" WHERE n.MaNV=:id",Map.of("id",id)).stream().findFirst();
    }

    public int insertAccount(String email,String passwordHash,LocalDateTime now) {
        var key=new GeneratedKeyHolder();
        db.update("""
            INSERT INTO tai_khoan(Email,MatKhau,VaiTro,TrangThai,NgayTao,updatedAt)
            VALUES(:email,:password,'STAFF','ACTIVE',:now,:now)
            """,new MapSqlParameterSource(Map.of("email",email,"password",passwordHash,"now",now)),key,new String[]{"MaTK"});
        return key.getKey().intValue();
    }

    public void insertStaff(int accountId,int stationId,String fullName,String phone) {
        db.update("""
            INSERT INTO nhan_vien(MaTK,MaTram,HoTen,SoDienThoai,TrangThaiLamViec) VALUES(:account,:station,:name,:phone,'ACTIVE')
            """,Map.of("account",accountId,"station",stationId,"name",fullName,"phone",phone));
    }

    public void update(int id,int stationId,String fullName,String phone) {
        db.update("UPDATE nhan_vien SET MaTram=:station,HoTen=:name,SoDienThoai=:phone WHERE MaNV=:id",
            Map.of("id",id,"station",stationId,"name",fullName,"phone",phone));
    }

    /** Trạng thái làm việc và trạng thái tài khoản luôn đổi cùng nhau. */
    public void setWorkStatus(int id,String status,LocalDateTime now) {
        db.update("""
            UPDATE nhan_vien n JOIN tai_khoan a ON a.MaTK=n.MaTK
            SET n.TrangThaiLamViec=:status,a.TrangThai=:status,a.updatedAt=:now WHERE n.MaNV=:id
            """,Map.of("id",id,"status",status,"now",now));
    }

    public List<Map<String,Object>> activeStations() {
        return db.queryForList("SELECT MaTram,TenTram FROM tram_xe WHERE TrangThai='ACTIVE' ORDER BY TenTram",Map.of());
    }

    public Map<String,Object> countDocuments(int id) {
        return db.queryForMap("""
            SELECT (SELECT COUNT(*) FROM bien_ban_giao_xe WHERE MaNVGiao=:id) SoBienBanGiao,
                (SELECT COUNT(*) FROM bien_ban_tra_xe WHERE MaNVNhan=:id) SoBienBanTra,
                (SELECT COUNT(*) FROM giay_phep_lai_xe WHERE MaNVXacMinh=:id) SoGPLX
            """,Map.of("id",id));
    }
}
