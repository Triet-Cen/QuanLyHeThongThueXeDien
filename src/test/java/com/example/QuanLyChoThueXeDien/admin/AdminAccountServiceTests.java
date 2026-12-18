package com.example.QuanLyChoThueXeDien.admin;

import com.example.QuanLyChoThueXeDien.admin.repositories.AdminAccountRepository;
import com.example.QuanLyChoThueXeDien.admin.services.AdminAccountService;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAccountServiceTests {
    static final String ADMIN="admin@example.com";
    final AdminAccountRepository repo=mock(AdminAccountRepository.class);
    final LocalDateTime now=LocalDateTime.of(2026,12,16,9,0);
    final AdminAccountService service=new AdminAccountService(repo,new RentalClock(Clock.fixed(now.atZone(RentalClock.ZONE).toInstant(),RentalClock.ZONE)));

    @BeforeEach void admins() { when(repo.lockActiveAdminEmails()).thenReturn(List.of(ADMIN)); }

    void target(int id,String email,String role,String status) {
        when(repo.lockAccount(id)).thenReturn(Optional.of(Map.of("MaTK",id,"Email",email,"VaiTro",role,"TrangThai",status)));
    }

    @Test void lockCustomerSetsInactive() {
        target(5,"hoang@gmail.com","CUSTOMER","ACTIVE");
        assertTrue(service.lock(5,ADMIN));
        verify(repo).updateStatus(5,"INACTIVE",now);
    }

    @Test void lockingTwiceIsNoOp() {
        target(5,"hoang@gmail.com","CUSTOMER","INACTIVE");
        assertFalse(service.lock(5,ADMIN));
        verify(repo,never()).updateStatus(anyInt(),any(),any());
    }

    @Test void adminCannotLockSelfSoLastActiveAdminStays() {
        target(1,ADMIN,"ADMIN","ACTIVE");
        assertThrows(IllegalStateException.class,()->service.lock(1,ADMIN.toUpperCase()));
        verify(repo,never()).updateStatus(anyInt(),any(),any());
    }

    @Test void lockedOrNonAdminActorIsForbidden() {
        assertThrows(ResponseStatusException.class,()->service.lock(5,"staff@example.com"));
        assertThrows(ResponseStatusException.class,()->service.unlock(5,"staff@example.com"));
        verify(repo,never()).lockAccount(anyInt());
    }

    @Test void missingAccountIsRejected() {
        when(repo.lockAccount(99)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,()->service.unlock(99,ADMIN));
    }

    @Test void unlockSetsActiveOnlyWhenLocked() {
        target(5,"hoang@gmail.com","CUSTOMER","INACTIVE");
        assertTrue(service.unlock(5,ADMIN));
        verify(repo).updateStatus(5,"ACTIVE",now);
        target(6,"lan@gmail.com","CUSTOMER","ACTIVE");
        assertFalse(service.unlock(6,ADMIN));
        verify(repo,never()).updateStatus(eq(6),any(),any());
    }

    @Test void unlockingResignedStaffIsBlocked() {
        when(repo.lockAccount(8)).thenReturn(Optional.of(Map.of("MaTK",8,"Email","nv@example.com","VaiTro","STAFF",
            "TrangThai","INACTIVE","TrangThaiLamViec","INACTIVE")));
        var error=assertThrows(IllegalStateException.class,()->service.unlock(8,ADMIN));
        assertEquals("Nhân viên đã nghỉ việc, mở lại ở trang Nhân viên.",error.getMessage());
        verify(repo,never()).updateStatus(anyInt(),any(),any());
    }
}
