package com.example.QuanLyChoThueXeDien.admin;

import com.example.QuanLyChoThueXeDien.admin.dtos.StaffForm;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminAccountRepository;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminStaffRepository;
import com.example.QuanLyChoThueXeDien.admin.services.AdminStaffService;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import org.junit.jupiter.api.*;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AdminStaffServiceTests {
    static final String ADMIN="admin@example.com";
    final AdminStaffRepository repo=mock(AdminStaffRepository.class);
    final AdminAccountRepository adminAccounts=mock(AdminAccountRepository.class);
    final AccountRepository accounts=mock(AccountRepository.class);
    final PasswordEncoder encoder=mock(PasswordEncoder.class);
    final LocalDateTime now=LocalDateTime.of(2026,12,17,9,0);
    final AdminStaffService service=new AdminStaffService(repo,adminAccounts,accounts,encoder,
        new RentalClock(Clock.fixed(now.atZone(RentalClock.ZONE).toInstant(),RentalClock.ZONE)));

    @BeforeEach void setup() {
        when(adminAccounts.lockActiveAdminEmails()).thenReturn(List.of(ADMIN));
        when(repo.activeStations()).thenReturn(List.of(Map.of("MaTram",2,"TenTram","Trạm Quận 8")));
        when(encoder.encode("matkhau123")).thenReturn("hash");
    }

    StaffForm form() {
        var form=new StaffForm();
        form.setEmail("NV.Moi@Example.com"); form.setPassword("matkhau123"); form.setConfirmPassword("matkhau123");
        form.setFullName(" Trần An "); form.setPhone("0901234567"); form.setStationId(2);
        return form;
    }

    void rejected(StaffForm form,String message) {
        assertEquals(message,assertThrows(IllegalArgumentException.class,()->service.create(form,ADMIN)).getMessage());
        verify(repo,never()).insertStaff(anyInt(),anyInt(),any(),any());
    }

    @Test void createsAccountThenProfile() {
        when(repo.insertAccount("nv.moi@example.com","hash",now)).thenReturn(20);
        service.create(form(),ADMIN);
        verify(repo).insertStaff(20,2,"Trần An","0901234567");
    }

    @Test void existingEmailIsRejectedIgnoringCase() {
        when(accounts.existsByEmail("nv.moi@example.com")).thenReturn(true);
        rejected(form(),"Email đã được đăng ký");
        verify(repo,never()).insertAccount(any(),any(),any());
    }

    @Test void emailTakenByConcurrentRequestIsRejected() {
        when(repo.insertAccount("nv.moi@example.com","hash",now)).thenThrow(new DuplicateKeyException("uq"));
        rejected(form(),"Email đã được đăng ký");
    }

    @Test void inactiveStationIsRejectedOnCreateAndUpdate() {
        var form=form(); form.setStationId(9);
        rejected(form,"Trạm không tồn tại hoặc đã ngừng hoạt động.");
        when(repo.findById(5)).thenReturn(Optional.of(Map.of("TrangThaiLamViec","ACTIVE")));
        assertThrows(IllegalArgumentException.class,()->service.update(5,form,ADMIN));
        verify(repo,never()).update(anyInt(),anyInt(),any(),any());
    }

    @Test void passwordLengthAndConfirmationAreChecked() {
        var mismatch=form(); mismatch.setConfirmPassword("khac12345");
        rejected(mismatch,"Mật khẩu xác nhận không khớp.");
        for(String password : List.of("ngan123","a".repeat(51))) {
            var form=form(); form.setPassword(password); form.setConfirmPassword(password);
            assertThrows(IllegalArgumentException.class,()->service.create(form,ADMIN));
        }
        verify(repo,never()).insertAccount(any(),any(),any());
    }

    @Test void resignAndReinstateAreIdempotent() {
        when(repo.findById(5)).thenReturn(Optional.of(Map.of("TrangThaiLamViec","ACTIVE")));
        assertFalse(service.reinstate(5,ADMIN));
        assertTrue(service.resign(5,ADMIN));
        verify(repo).setWorkStatus(5,"INACTIVE",now);
        when(repo.findById(5)).thenReturn(Optional.of(Map.of("TrangThaiLamViec","INACTIVE")));
        assertFalse(service.resign(5,ADMIN));
        assertTrue(service.reinstate(5,ADMIN));
        verify(repo).setWorkStatus(5,"ACTIVE",now);
    }

    @Test void workStatusUpdateTouchesBothTables() {
        var db=mock(NamedParameterJdbcTemplate.class);
        new AdminStaffRepository(db).setWorkStatus(5,"INACTIVE",now);
        var sql=ArgumentCaptor.forClass(String.class);
        verify(db).update(sql.capture(),eq(Map.of("id",5,"status","INACTIVE","now",now)));
        assertTrue(sql.getValue().contains("n.TrangThaiLamViec=:status") && sql.getValue().contains("a.TrangThai=:status"));
    }

    @Test void onlyActiveAdminMayAct() {
        assertThrows(ResponseStatusException.class,()->service.create(form(),"staff@example.com"));
        assertThrows(ResponseStatusException.class,()->service.resign(5,"staff@example.com"));
        verify(repo,never()).insertAccount(any(),any(),any());
        verify(repo,never()).setWorkStatus(anyInt(),any(),any());
    }
}
