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

    @Test void lockCustomerSetsInactiveAndNotifiesReasonWithoutTouchingRentals() {
        target(5,"hoang@gmail.com","CUSTOMER","ACTIVE");
        assertTrue(service.lock(5,"  Gian lận thanh toán ",ADMIN));
        verify(repo).updateStatus(5,"INACTIVE",now);
        verify(repo).insertLockNotification(5,"Gian lận thanh toán",now);
        verify(repo,never()).countOpenRentals(anyInt());
    }

    @Test void lockingTwiceIsNoOp() {
        target(5,"hoang@gmail.com","CUSTOMER","INACTIVE");
        assertFalse(service.lock(5,"Lý do",ADMIN));
        verify(repo,never()).updateStatus(anyInt(),any(),any());
        verify(repo,never()).insertLockNotification(anyInt(),any(),any());
    }

    @Test void adminCannotLockSelfSoLastActiveAdminStays() {
        target(1,ADMIN,"ADMIN","ACTIVE");
        assertThrows(IllegalStateException.class,()->service.lock(1,"Lý do",ADMIN.toUpperCase()));
        verify(repo,never()).updateStatus(anyInt(),any(),any());
    }

    @Test void reasonIsRequiredAndAtMost255Chars() {
        assertThrows(IllegalArgumentException.class,()->service.lock(5,"  ",ADMIN));
        assertThrows(IllegalArgumentException.class,()->service.lock(5,"x".repeat(256),ADMIN));
        verify(repo,never()).lockAccount(anyInt());
    }

    @Test void lockedOrNonAdminActorIsForbidden() {
        assertThrows(ResponseStatusException.class,()->service.lock(5,"Lý do","staff@example.com"));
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
}
