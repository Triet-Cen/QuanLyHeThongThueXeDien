package com.example.QuanLyChoThueXeDien.maintenance;

import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceFilter;
import com.example.QuanLyChoThueXeDien.maintenance.entities.VehicleMaintenance;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceService;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceNotificationService;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class MaintenanceServiceTests {
    private final VehicleMaintenanceRepository maintenances = mock(VehicleMaintenanceRepository.class);
    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final RentalRepository rentals = mock(RentalRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final LicenseVerifierRepository staffProfiles = mock(LicenseVerifierRepository.class);
    private final RentalClock clock = mock(RentalClock.class);
    private final MaintenanceNotificationService notifications = mock(MaintenanceNotificationService.class);
    private final MaintenanceService service = new MaintenanceService(maintenances, vehicles, rentals, accounts,
            staffProfiles, new VehicleStatusService(maintenances, rentals), clock, notifications);

    private final LocalDateTime now = LocalDateTime.of(2026, 12, 9, 10, 0);
    private final Station station = new Station();
    private final Vehicle vehicle = new Vehicle();
    private final VehicleMaintenance ticket = new VehicleMaintenance();
    private final LicenseVerifier staff = mock(LicenseVerifier.class);

    @BeforeEach
    void setUp() {
        when(clock.now()).thenReturn(now);
        station.setStationId(1);

        account("staff", "STAFF");
        account("admin", "ADMIN");
        when(staff.getStation()).thenReturn(station);
        when(staffProfiles.findByAccount_Email("staff")).thenReturn(Optional.of(staff));

        vehicle.setVehicleId(3);
        vehicle.setStation(station);
        vehicle.setVehicleModel(mock(com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel.class));
        vehicle.setLicensePlate("51A-12345");
        vehicle.setVehicleStatus("Maintenance");
        vehicle.setBatteryLevel(new BigDecimal("40"));
        when(vehicles.findForUpdate(3)).thenReturn(Optional.of(vehicle));

        ticket.setMaintenanceId(7);
        ticket.setVehicle(vehicle);
        ticket.setStartedAt(now.minusHours(2));
        ticket.setStatus(VehicleMaintenance.PENDING);
        when(maintenances.findVehicleId(7)).thenReturn(Optional.of(3));
        when(maintenances.findForUpdate(7)).thenReturn(Optional.of(ticket));
    }

    private void account(String email, String role) {
        Account account = new Account();
        account.setEmail(email);
        account.setRole(role);
        account.setStatus("ACTIVE");
        when(accounts.findByEmail(email)).thenReturn(Optional.of(account));
    }

    // ==================== HOÀN TẤT ====================

    @Test
    void battery79IsRejectedBeforeAnyLock() {
        assertThrows(IllegalArgumentException.class, () -> service.complete("staff", 7, new BigDecimal("79.99")));
        assertThrows(IllegalArgumentException.class, () -> service.complete("staff", 7, new BigDecimal("100.01")));
        verifyNoInteractions(vehicles);
        assertNull(ticket.getCompletedAt());
    }

    @Test
    void battery80CompletesAndVehicleBecomesAvailable() {
        service.complete("staff", 7, new BigDecimal("80"));

        assertEquals(VehicleMaintenance.COMPLETED, ticket.getStatus());
        assertEquals(now, ticket.getCompletedAt());
        assertEquals(new BigDecimal("80"), ticket.getBatteryAfter());
        assertSame(staff, ticket.getConfirmedBy());
        assertEquals(new BigDecimal("80"), vehicle.getBatteryLevel());
        assertEquals("Available", vehicle.getVehicleStatus());
        verify(notifications).notifyStationAndAdmins(same(vehicle), any(), eq("Hoàn tất phiếu bảo trì BT7"),
                argThat(c -> c.contains("pin 80%") && c.contains("Available") && c.contains("Staff ")), eq(now));

        // Khóa xe trước phiếu; ghi phiếu xuống DB trước khi tính lại trạng thái xe.
        InOrder order = inOrder(vehicles, maintenances, rentals);
        order.verify(vehicles).findForUpdate(3);
        order.verify(maintenances).findForUpdate(7);
        order.verify(maintenances).flush();
        order.verify(maintenances).findOpenMaintenanceIdsForPickup(3);
        order.verify(rentals).findOtherPickupStatuses(3, null);
    }

    @Test
    void completeWithFutureBookingReturnsVehicleToBooked() {
        when(rentals.findOtherPickupStatuses(3, null)).thenReturn(List.of("BOOKED"));
        service.complete("staff", 7, new BigDecimal("90"));
        assertEquals("Booked", vehicle.getVehicleStatus());
    }

    @Test
    void adminCompletesWithoutStaffConfirmer() {
        service.complete("admin", 7, new BigDecimal("95.5"));
        assertEquals(VehicleMaintenance.COMPLETED, ticket.getStatus());
        assertNull(ticket.getConfirmedBy());
    }

    // Request thứ hai chờ khóa xe, khi vào được thì đọc lại phiếu đã hoàn tất.
    @Test
    void secondCompleteAfterLockSeesClosedTicketAndFails() {
        service.complete("staff", 7, new BigDecimal("90"));
        LocalDateTime firstCompletedAt = ticket.getCompletedAt();

        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> service.complete("admin", 7, new BigDecimal("100")));
        assertTrue(error.getMessage().contains("đã được hoàn tất"));
        assertEquals(firstCompletedAt, ticket.getCompletedAt());
        assertEquals(new BigDecimal("90"), ticket.getBatteryAfter());
        assertSame(staff, ticket.getConfirmedBy());
        verify(notifications, times(1)).notifyStationAndAdmins(any(), any(), any(), any(), any());
    }

    @Test
    void completeRequiresVehicleInMaintenance() {
        vehicle.setVehicleStatus("Available");
        assertThrows(IllegalArgumentException.class, () -> service.complete("staff", 7, new BigDecimal("90")));
        assertNull(ticket.getCompletedAt());
    }

    // ==================== BẮT ĐẦU XỬ LÝ ====================

    @Test
    void startMovesPendingToInProgressOnlyOnce() {
        service.start("staff", 7);
        assertEquals(VehicleMaintenance.IN_PROGRESS, ticket.getStatus());
        assertEquals("Maintenance", vehicle.getVehicleStatus());

        assertThrows(IllegalArgumentException.class, () -> service.start("staff", 7));
    }

    @Test
    void inProgressTicketCanStillBeCompleted() {
        ticket.setStatus(VehicleMaintenance.IN_PROGRESS);
        service.complete("staff", 7, new BigDecimal("85"));
        assertEquals(VehicleMaintenance.COMPLETED, ticket.getStatus());
    }

    // ==================== MỞ PHIẾU TAY ====================

    @Test
    void openForBookedVehicleIsAllowedAndMovesVehicleToMaintenance() {
        vehicle.setVehicleStatus("Booked");
        when(rentals.findOtherPickupStatuses(3, null)).thenReturn(List.of("BOOKED"));
        when(maintenances.save(any())).thenAnswer(call -> {
            VehicleMaintenance saved = call.getArgument(0);
            saved.setMaintenanceId(11);
            return saved;
        });

        assertEquals(11, service.open("admin", 3, "  Bảo dưỡng định kỳ  "));
        verify(notifications).notifyStationAndAdmins(same(vehicle), any(), eq("Mở phiếu bảo trì BT11"),
                argThat(c -> c.contains("Bảo dưỡng định kỳ") && c.contains("1 đơn đã đặt") && c.contains("Admin admin")), eq(now));

        assertEquals("Maintenance", vehicle.getVehicleStatus());
        verify(maintenances).save(argThat(m -> VehicleMaintenance.PENDING.equals(m.getStatus())
                && "Bảo dưỡng định kỳ".equals(m.getReason())
                && now.equals(m.getStartedAt())
                && m.getVehicle() == vehicle));
    }

    @Test
    void openForRentedVehicleIsRejected() {
        vehicle.setVehicleStatus("Rented");
        assertThrows(IllegalArgumentException.class, () -> service.open("admin", 3, "Sạc pin"));

        vehicle.setVehicleStatus("Available");
        when(rentals.findOtherPickupStatuses(3, null)).thenReturn(List.of("RENTED"));
        assertThrows(IllegalArgumentException.class, () -> service.open("admin", 3, "Sạc pin"));

        verify(maintenances, never()).save(any());
        assertEquals("Available", vehicle.getVehicleStatus());
    }

    @Test
    void openWhenTicketAlreadyOpenIsRejected() {
        vehicle.setVehicleStatus("Available");
        when(maintenances.findOpenMaintenanceIdsForPickup(3)).thenReturn(List.of(7));
        assertThrows(IllegalArgumentException.class, () -> service.open("staff", 3, "Sạc pin"));
        verify(maintenances, never()).save(any());
    }

    @Test
    void openRequiresReason() {
        vehicle.setVehicleStatus("Available");
        assertThrows(IllegalArgumentException.class, () -> service.open("staff", 3, "   "));
        verifyNoInteractions(vehicles);
    }

    // ==================== QUYỀN ====================

    @Test
    void staffCannotTouchVehicleOfAnotherStation() {
        Station other = new Station();
        other.setStationId(2);
        vehicle.setStation(other);

        assertThrows(IllegalArgumentException.class, () -> service.complete("staff", 7, new BigDecimal("90")));
        assertThrows(IllegalArgumentException.class, () -> service.start("staff", 7));
        assertNull(ticket.getCompletedAt());
        assertEquals(VehicleMaintenance.PENDING, ticket.getStatus());
    }

    @Test
    void customerIsForbidden() {
        account("customer", "CUSTOMER");
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> service.complete("customer", 7, new BigDecimal("90")));
    }

    @Test
    void staffListIsForcedToOwnStation() {
        service.list("staff", new MaintenanceFilter(MaintenanceFilter.OPEN, 2, null, null, " 51A "));
        verify(maintenances).search(true, null, 1, null, null, "%51a%");
    }

    @Test
    void adminListCanFilterAnyStationAndStatus() {
        service.list("admin", new MaintenanceFilter("completed", 2, null, null, null));
        verify(maintenances).search(false, VehicleMaintenance.COMPLETED, 2, null, null, null);
    }
}
