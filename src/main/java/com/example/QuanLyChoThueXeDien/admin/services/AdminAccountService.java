package com.example.QuanLyChoThueXeDien.admin.services;

import static com.example.QuanLyChoThueXeDien.auth.entities.AccountStatus.*;

import com.example.QuanLyChoThueXeDien.admin.repositories.AdminAccountRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class AdminAccountService {
    private final AdminAccountRepository accounts;
    private final RentalClock clock;

    /** Trả về false nếu tài khoản đã bị khóa trước đó. Không đụng tới đơn thuê của khách (K1). */
    @Transactional
    public boolean lock(int id,String adminEmail) {
        Map<String,Object> target=lockTarget(id,adminEmail);
        // Người thao tác là Admin ACTIVE và không được tự khóa, nên luôn còn ít nhất một Admin ACTIVE.
        if(adminEmail.equalsIgnoreCase((String) target.get("Email")))
            throw new IllegalStateException("Không thể tự khóa tài khoản của chính mình.");
        if(INACTIVE.equalsIgnoreCase((String) target.get("TrangThai"))) return false;
        accounts.updateStatus(id,INACTIVE,clock.now());
        return true;
    }

    /** Trả về false nếu tài khoản đang hoạt động sẵn. */
    @Transactional
    public boolean unlock(int id,String adminEmail) {
        Map<String,Object> target=lockTarget(id,adminEmail);
        if(ACTIVE.equalsIgnoreCase((String) target.get("TrangThai"))) return false;
        String workStatus=(String) target.get("TrangThaiLamViec");
        if("STAFF".equalsIgnoreCase((String) target.get("VaiTro")) && workStatus!=null && !ACTIVE.equalsIgnoreCase(workStatus))
            throw new IllegalStateException("Nhân viên đã nghỉ việc, mở lại ở trang Nhân viên.");
        accounts.updateStatus(id,ACTIVE,clock.now());
        return true;
    }

    private Map<String,Object> lockTarget(int id,String adminEmail) {
        // Khóa dòng các Admin ACTIVE trước: hai Admin khóa nhau cùng lúc thì người chạy sau thấy mình đã bị khóa.
        if(accounts.lockActiveAdminEmails().stream().noneMatch(adminEmail::equalsIgnoreCase))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return accounts.lockAccount(id).orElseThrow(() -> new IllegalArgumentException("Tài khoản không tồn tại."));
    }
}
