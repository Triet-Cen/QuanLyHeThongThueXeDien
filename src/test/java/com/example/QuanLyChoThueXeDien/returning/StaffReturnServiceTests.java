package com.example.QuanLyChoThueXeDien.returning;

import com.example.QuanLyChoThueXeDien.Cloudinary.CloudinaryReturningImages;
import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import com.example.QuanLyChoThueXeDien.auth.entities.CustomerProfile;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.rental.entities.HandoverReport;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.rental.entities.RentalHistory;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.returning.dtos.ReturnForm;
import com.example.QuanLyChoThueXeDien.returning.entities.ReturningReport;
import com.example.QuanLyChoThueXeDien.returning.repositories.ReturningReportRepository;
import com.example.QuanLyChoThueXeDien.returning.services.StaffReturnService;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceNotificationService;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.junit.jupiter.api.Test;

import com.example.QuanLyChoThueXeDien.payment.services.PaymentService;
import com.example.QuanLyChoThueXeDien.returning.repositories.ExtraFeeRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StaffReturnServiceTests {
    private final RentalRepository rentals = mock(RentalRepository.class);
    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final VehicleMaintenanceRepository maintenances = mock(VehicleMaintenanceRepository.class);
    private final ReturningReportRepository returnReports = mock(ReturningReportRepository.class);
    private final LicenseVerifierRepository staffProfiles = mock(LicenseVerifierRepository.class);
    private final CloudinaryReturningImages images = mock(CloudinaryReturningImages.class);
    private final ExtraFeeRepository extraFees = mock(ExtraFeeRepository.class);
    private final PaymentService paymentService = mock(PaymentService.class);
    private final RentalClock clock = mock(RentalClock.class);
    private final EntityManager em = mock(EntityManager.class);
    private final MaintenanceNotificationService maintenanceNotifications = mock(MaintenanceNotificationService.class);
    private final StaffReturnService service = new StaffReturnService(
            rentals, vehicles, returnReports, staffProfiles, images, extraFees, paymentService, clock, em, maintenances,
            new VehicleStatusService(maintenances, rentals), maintenanceNotifications);

    private final LocalDateTime due = LocalDateTime.of(2026, 12, 7, 10, 0);
    private final Rental rental = new Rental();
    private final Vehicle vehicle = new Vehicle();
    private final Station station = new Station();
    private final LicenseVerifier staff = mock(LicenseVerifier.class);
    private final ReturnForm form = new ReturnForm();

    @BeforeEach
    void prepare() {
        var staffAccount = new Account();
        staffAccount.setAccountId(7);
        staffAccount.setRole("STAFF");
        staffAccount.setStatus("ACTIVE");
        when(staff.getAccount()).thenReturn(staffAccount);
        when(staff.getStation()).thenReturn(station);
        when(staffProfiles.findByAccount_Email("staff")).thenReturn(Optional.of(staff));

        var customerAccount = new Account();
        customerAccount.setAccountId(8);
        var customer = new CustomerProfile();
        customer.setAccount(customerAccount);

        station.setStationId(1);
        vehicle.setVehicleId(3);
        vehicle.setStation(station);
        vehicle.setVehicleModel(mock(com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel.class));
        vehicle.setVehicleStatus("Rented");
        rental.setRentalId(123);
        rental.setCustomer(customer);
        rental.setVehicle(vehicle);
        rental.setPickupStation(station);
        rental.setStatus("RENTED");
        rental.setEndAt(due);
        rental.setDailyRate(new BigDecimal("1200000"));

        var handover = new HandoverReport();
        handover.setHandedOverAt(due.minusDays(1));

        when(rentals.findById(123)).thenReturn(Optional.of(rental));
        when(vehicles.findForUpdate(3)).thenReturn(Optional.of(vehicle));
        when(rentals.findHandover(123)).thenReturn(Optional.of(handover));
        when(clock.now()).thenReturn(due.plusHours(3));

        form.setReturnedAt(due);
        form.setBatteryLevel(new BigDecimal("90"));
        form.setVehicleCondition(ReturningReport.NORMAL);
        when(images.uploadImages(eq(123), any())).thenReturn(List.of("return-images/don-123/a"));
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void clearSynchronization() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    private boolean receive() {
        return service.receive("staff", 123, form, List.of());
    }

    @Test
    void onTimeNormalReturnCompletesAndFreesVehicle() {
        assertTrue(receive());
        assertEquals("COMPLETED", rental.getStatus());
        assertEquals("Available", vehicle.getVehicleStatus());
        assertEquals(new BigDecimal("90"), vehicle.getBatteryLevel());
        verify(em).persist(isA(ReturningReport.class));
        verify(em).persist(isA(RentalHistory.class));
    }

    @Test
    void vehicleWithNextBookingBecomesBooked() {
        when(rentals.findOtherPickupStatuses(3, 123)).thenReturn(List.of("BOOKED"));
        assertTrue(receive());
        assertEquals("Booked", vehicle.getVehicleStatus());
    }

    @Test
    void batteryBelow80GoesToMaintenanceWithOneTicket() {
        form.setBatteryLevel(new BigDecimal("79.99"));
        assertTrue(receive());
        assertEquals("Maintenance", vehicle.getVehicleStatus());
        verify(maintenances).openMaintenance(eq(3), isNull(), anyString(), eq(due.plusHours(3)));
        verify(maintenanceNotifications).notifyStationAndAdmins(same(vehicle), any(), eq("Mở phiếu bảo trì khi trả xe"), anyString(), eq(due.plusHours(3)));
    }

    @Test
    void damagedWithZeroFeeOnTimeCompletesAndGoesToMaintenance() {
        form.setVehicleCondition(ReturningReport.DAMAGED);
        form.setNotes("Xước nhẹ");
        form.setDamageSeverity("LOW");
        form.setDamageFee(BigDecimal.ZERO);
        assertTrue(receive());
        assertEquals("COMPLETED", rental.getStatus());
        assertEquals("Maintenance", vehicle.getVehicleStatus());
        verify(extraFees).insertIncident(eq(3), eq(123), anyInt(), eq(due), eq("Xước nhẹ"), eq("LOW"), any());
        verify(extraFees, never()).insertFee(anyInt(), any(), anyString(), any(), anyString(), any());
    }

    @Test
    void damagedAndLowBatteryOpensOneTicketWithBothReasons() {
        form.setVehicleCondition(ReturningReport.DAMAGED);
        form.setNotes("Xước nhẹ");
        form.setDamageSeverity("LOW");
        form.setDamageFee(BigDecimal.ZERO);
        form.setBatteryLevel(new BigDecimal("50.00"));
        assertTrue(receive());
        assertEquals("Maintenance", vehicle.getVehicleStatus());
        verify(maintenances, times(1)).openMaintenance(eq(3), any(),
                eq("Hư hỏng khi trả xe đơn #123; pin 50%"), any());
    }

    @Test
    void feeUsesEnteredReturnTimeNotClickTime() {
        // Staff bấm lúc 13:00 nhưng xe về đúng 10:00: không có phí trễ.
        assertTrue(receive());
        verify(em).persist(argThat(saved ->
                saved instanceof ReturningReport report && due.equals(report.getReturnedAt())));
    }

    @Test
    void lateReturnSavesReportButKeepsRentalOpen() {
        form.setReturnedAt(due.plusMinutes(1));
        assertFalse(receive());
        assertEquals("RENTED", rental.getStatus());
        assertEquals("Rented", vehicle.getVehicleStatus());
        verify(em).persist(isA(ReturningReport.class));
        verify(em, never()).persist(isA(RentalHistory.class));
    }

    @Test
    void returnTimeInFutureOrBeforeHandoverIsRejected() {
        form.setReturnedAt(due.plusHours(4));
        assertThrows(IllegalArgumentException.class, this::receive);
        form.setReturnedAt(due.minusDays(2));
        assertThrows(IllegalArgumentException.class, this::receive);
        form.setReturnedAt(null);
        assertThrows(IllegalArgumentException.class, this::receive);
        verify(em, never()).persist(any());
        verifyNoInteractions(images);
    }

    @Test
    void damagedReturnKeepsRentalOpen() {
        form.setVehicleCondition(ReturningReport.DAMAGED);
        form.setNotes("Trầy cản sau");
        form.setDamageSeverity("MEDIUM");
        form.setDamageFee(new BigDecimal("500000"));
        assertFalse(receive());
        assertEquals("RENTED", rental.getStatus());
        verify(extraFees).insertFee(eq(123), any(), eq("DAMAGE_FEE"), eq(new BigDecimal("500000")), anyString(), any());
    }

    @Test
    void missingPhotoSavesNothing() {
        when(images.uploadImages(eq(123), any())).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class, this::receive);
        verify(em, never()).persist(any());
    }

    @Test
    void staffOfAnotherStationIsRejected() {
        var otherStation = new Station();
        otherStation.setStationId(2);
        when(staff.getStation()).thenReturn(otherStation);
        assertThrows(IllegalArgumentException.class, this::receive);
        verify(em, never()).persist(any());
        verifyNoInteractions(images);
    }

    @Test
    void secondReceiveIsRejected() {
        when(returnReports.findByRental_RentalId(123)).thenReturn(Optional.of(new ReturningReport()));
        assertThrows(IllegalArgumentException.class, this::receive);
        verify(em, never()).persist(any());
    }

    @Test
    void completeRejectedWhenFeesUnpaid() {
        when(returnReports.findByRental_RentalId(123)).thenReturn(Optional.of(new ReturningReport()));
        when(extraFees.hasUnpaid(123)).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> service.completeReturn("staff", 123));
        assertEquals("RENTED", rental.getStatus());
    }

    @Test
    void completeSucceedsWhenNoUnpaidFees() {
        var report = new ReturningReport();
        report.setBatteryLevel(new BigDecimal("90"));
        report.setVehicleCondition(ReturningReport.NORMAL);
        when(returnReports.findByRental_RentalId(123)).thenReturn(Optional.of(report));
        when(extraFees.hasUnpaid(123)).thenReturn(false);
        service.completeReturn("staff", 123);
        assertEquals("COMPLETED", rental.getStatus());
        assertEquals("Available", vehicle.getVehicleStatus());
    }

    @Test
    void collectCashDelegatesAfterStationCheck() {
        when(paymentService.recordCashFee(123, "key1", 7)).thenReturn(new BigDecimal("200000"));
        assertEquals(new BigDecimal("200000"), service.collectCash("staff", 123, "key1"));
    }

    @Test
    void collectCashRejectedForOtherStation() {
        var otherStation = new Station();
        otherStation.setStationId(2);
        when(staff.getStation()).thenReturn(otherStation);
        assertThrows(IllegalArgumentException.class, () -> service.collectCash("staff", 123, "key1"));
        verifyNoInteractions(paymentService);
    }
}
