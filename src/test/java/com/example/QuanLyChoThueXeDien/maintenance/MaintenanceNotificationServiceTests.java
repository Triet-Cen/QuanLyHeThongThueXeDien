package com.example.QuanLyChoThueXeDien.maintenance;

import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceNotificationService;
import com.example.QuanLyChoThueXeDien.rental.entities.BookingNotification;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class MaintenanceNotificationServiceTests {
    private final LicenseVerifierRepository staffProfiles = mock(LicenseVerifierRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final EntityManager em = mock(EntityManager.class);
    private final MaintenanceNotificationService service =
            new MaintenanceNotificationService(staffProfiles, accounts, em);

    @Test
    void notifiesStationStaffAndAdminsOnceExceptActor() {
        Station station = new Station();
        station.setStationId(1);
        Vehicle vehicle = new Vehicle();
        vehicle.setStation(station);
        LocalDateTime now = LocalDateTime.of(2026, 12, 9, 10, 0);
        when(staffProfiles.findActiveStaffAccountIds(1)).thenReturn(List.of(7, 8));
        // Tài khoản 9 xuất hiện ở cả hai nguồn vẫn chỉ nhận 1 thông báo.
        when(accounts.findActiveAdminAccountIds()).thenReturn(List.of(1, 9, 8));

        service.notifyStationAndAdmins(vehicle, 7, "Tiêu đề", "Nội dung", now);

        var captor = ArgumentCaptor.forClass(BookingNotification.class);
        verify(em, times(3)).persist(captor.capture());
        assertEquals(List.of(8, 1, 9), captor.getAllValues().stream()
                .map(n -> ReflectionTestUtils.getField(n, "accountId")).toList());
        assertEquals("Nội dung", ReflectionTestUtils.getField(captor.getValue(), "content"));
        assertEquals(now, ReflectionTestUtils.getField(captor.getValue(), "sentAt"));
    }
}
