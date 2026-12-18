package com.example.QuanLyChoThueXeDien.admin.services;

import static com.example.QuanLyChoThueXeDien.auth.entities.AccountStatus.*;

import com.example.QuanLyChoThueXeDien.admin.dtos.StaffForm;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminAccountRepository;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminStaffRepository;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminStaffService {
    private static final String EMAIL_TAKEN = "Email đã được đăng ký";

    private final AdminStaffRepository staff;
    private final AdminAccountRepository adminAccounts;
    private final AccountRepository accounts;
    private final PasswordEncoder passwordEncoder;
    private final RentalClock clock;

    @Transactional
    public void create(StaffForm form,String adminEmail) {
        requireActiveAdmin(adminEmail);
        String name=checkedName(form);
        requireActiveStation(form.getStationId());
        int passwordBytes=form.getPassword().getBytes(StandardCharsets.UTF_8).length;
        if(passwordBytes<8 || passwordBytes>50)
            throw new IllegalArgumentException("Mật khẩu phải từ 8 đến 50 ký tự (chữ có dấu tính nhiều hơn 1).");
        if(!form.getPassword().equals(form.getConfirmPassword()))
            throw new IllegalArgumentException("Mật khẩu xác nhận không khớp.");
        String email=form.getEmail().trim().toLowerCase(Locale.ROOT);
        if(accounts.existsByEmail(email)) throw new IllegalArgumentException(EMAIL_TAKEN);
        int accountId;
        try {
            accountId=staff.insertAccount(email,passwordEncoder.encode(form.getPassword()),clock.now());
        } catch(DuplicateKeyException e) { throw new IllegalArgumentException(EMAIL_TAKEN,e); }
        staff.insertStaff(accountId,form.getStationId(),name,form.getPhone());
    }

    @Transactional
    public void update(int id,StaffForm form,String adminEmail) {
        requireActiveAdmin(adminEmail);
        find(id);
        String name=checkedName(form);
        requireActiveStation(form.getStationId());
        staff.update(id,form.getStationId(),name,form.getPhone());
    }

    /** Trả về false nếu nhân viên đã nghỉ việc trước đó. */
    @Transactional
    public boolean resign(int id,String adminEmail) { return changeWorkStatus(id,INACTIVE,adminEmail); }

    /** Trả về false nếu nhân viên đang làm việc sẵn. */
    @Transactional
    public boolean reinstate(int id,String adminEmail) { return changeWorkStatus(id,ACTIVE,adminEmail); }

    private boolean changeWorkStatus(int id,String status,String adminEmail) {
        requireActiveAdmin(adminEmail);
        if(status.equalsIgnoreCase((String) find(id).get("TrangThaiLamViec"))) return false;
        staff.setWorkStatus(id,status,clock.now());
        return true;
    }

    private void requireActiveAdmin(String adminEmail) {
        // Khóa dòng Admin ACTIVE như AdminAccountService, nên hai thao tác quản trị tài khoản không chạy xen nhau.
        if(adminAccounts.lockActiveAdminEmails().stream().noneMatch(adminEmail::equalsIgnoreCase))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
    }

    private Map<String,Object> find(int id) {
        return staff.findById(id).orElseThrow(() -> new IllegalArgumentException("Nhân viên không tồn tại."));
    }

    private String checkedName(StaffForm form) {
        String name=form.getFullName().trim();
        if(name.length()<3) throw new IllegalArgumentException("Họ tên phải có ít nhất 3 ký tự.");
        return name;
    }

    private void requireActiveStation(Integer stationId) {
        if(staff.activeStations().stream().noneMatch(station -> stationId.equals(station.get("MaTram"))))
            throw new IllegalArgumentException("Trạm không tồn tại hoặc đã ngừng hoạt động.");
    }
}
