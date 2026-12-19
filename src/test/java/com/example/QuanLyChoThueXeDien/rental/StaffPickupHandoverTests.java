package com.example.QuanLyChoThueXeDien.rental;

import com.example.QuanLyChoThueXeDien.Cloudinary.CloudinaryHandoverImages;
import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import com.example.QuanLyChoThueXeDien.auth.entities.CustomerProfile;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.license.repositories.DrivingLicenseRepository;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.license.dtos.DrivingLicenseForm;
import com.example.QuanLyChoThueXeDien.license.services.DrivingLicenseService;
import com.example.QuanLyChoThueXeDien.rental.entities.RentalHistory;
import com.example.QuanLyChoThueXeDien.payment.repositories.PaymentRepository;
import com.example.QuanLyChoThueXeDien.rental.dtos.HandoverForm;
import com.example.QuanLyChoThueXeDien.rental.entities.HandoverReport;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.rental.services.StaffPickupService;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceNotificationService;
import com.example.QuanLyChoThueXeDien.returning.repositories.ExtraFeeRepository;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class StaffPickupHandoverTests {
    private final RentalRepository rentals = mock(RentalRepository.class);
    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final VehicleMaintenanceRepository maintenances = mock(VehicleMaintenanceRepository.class);
    private final AccountRepository accounts = mock(AccountRepository.class);
    private final DrivingLicenseRepository licenses = mock(DrivingLicenseRepository.class);
    private final PaymentRepository payments = mock(PaymentRepository.class);
    private final RentalClock clock = mock(RentalClock.class);
    private final EntityManager em = mock(EntityManager.class);
    private final CloudinaryHandoverImages images = mock(CloudinaryHandoverImages.class);
    private final LicenseVerifierRepository staffProfiles = mock(LicenseVerifierRepository.class);
    private final ExtraFeeRepository incidents = mock(ExtraFeeRepository.class);
    private final MaintenanceNotificationService maintenanceNotifications = mock(MaintenanceNotificationService.class);
    private final DrivingLicenseService licenseService = mock(DrivingLicenseService.class);
    private final DrivingLicense license = new DrivingLicense();
    private final StaffPickupService service = new StaffPickupService(rentals, vehicles, accounts, licenses,
            payments, clock, em, images, staffProfiles, maintenances,
            new VehicleStatusService(maintenances, rentals), incidents, maintenanceNotifications, licenseService);
    private final TestTransactions transactions = new TestTransactions();
    private final Rental rental = new Rental();
    private final HandoverForm form = new HandoverForm();
    private final LicenseVerifier staffProfile = mock(LicenseVerifier.class);
    private final LocalDateTime now = LocalDateTime.of(2026, 11, 30, 10, 0);
    private final List<String> uploadedIds = List.of("handover-images/don-123/own-image");

    @BeforeEach void prepare() {
        var staff = new Account();
        staff.setAccountId(7);
        staff.setRole("STAFF");
        staff.setStatus("ACTIVE");
        var account = new Account();
        account.setAccountId(8);
        account.setEmail("customer");
        var customer = new CustomerProfile();
        customer.setCustomerId(9);
        customer.setPhone("0900000000");
        customer.setAccount(account);
        var station = new Station();
        station.setStationId(1);
        var vehicle = new Vehicle();
        vehicle.setVehicleId(3);
        vehicle.setStation(station);
        vehicle.setVehicleStatus("Booked");
        rental.setRentalId(123);
        rental.setCustomer(customer);
        rental.setVehicle(vehicle);
        rental.setPickupStation(station);
        rental.setStatus("BOOKED");
        rental.setStartAt(now.minusMinutes(5));
        rental.setEndAt(now.plusDays(1));

        license.setLicenseClass("B");
        license.setVerificationStatus(DrivingLicense.VERIFIED);
        license.setExpiryDate(now.plusYears(1).toLocalDate());
        form.setBatteryLevel(new BigDecimal("88.50"));
        form.setInteriorCondition(" Nội thất tốt ");
        form.setExteriorCondition(" Ngoại thất tốt ");
        form.setNotes(" Ghi chú ");
        when(accounts.findByEmail("staff")).thenReturn(Optional.of(staff));
        when(staffProfiles.findByAccount_Email("staff")).thenReturn(Optional.of(staffProfile));
        when(staffProfile.getStaffId()).thenReturn(99);
        when(staffProfile.getAccount()).thenReturn(staff);
        when(staffProfile.getStation()).thenReturn(station);
        when(rentals.findById(123)).thenReturn(Optional.of(rental));
        when(vehicles.findForUpdate(3)).thenReturn(Optional.of(vehicle));
        when(licenses.findByCustomer_Account_Email("customer")).thenReturn(Optional.of(license));
        when(payments.isRentalPaid(123)).thenReturn(true);
        when(clock.now()).thenReturn(now);
        when(images.uploadImages(123, List.of())).thenReturn(uploadedIds);
    }

    // ==================== BR47: xe không đạt khi giao ====================

    @Test void vehicleFailureRecordsIncidentOpensMaintenanceAndKeepsRentalBooked() {
        rental.getVehicle().setVehicleModel(mock(com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel.class));
        when(staffProfile.getStation()).thenReturn(rental.getPickupStation());
        when(incidents.insertIncident(3, 123, 99, now, "Phanh kêu", "HIGH", null)).thenReturn(55);
        when(maintenances.findOpenMaintenanceIdsForPickup(3)).thenReturn(List.of(), List.of(77));

        service.reportVehicleFailure("staff", 123, " Phanh kêu ", "HIGH");

        verify(maintenances).openMaintenance(eq(3), eq(55), startsWith("Xe không đạt khi giao đơn #123: Phanh kêu"), eq(now));
        assertEquals("BOOKED", rental.getStatus());
        assertEquals("Maintenance", rental.getVehicle().getVehicleStatus());
        verify(maintenanceNotifications).notifyStationAndAdmins(same(rental.getVehicle()), eq(7),
                anyString(), contains("hoàn 100%"), eq(now));
    }

    @Test void vehicleFailureFromAnotherStationIsRejected() {
        var other = new Station();
        other.setStationId(2);
        when(staffProfile.getStation()).thenReturn(other);

        assertThrows(IllegalArgumentException.class,
                () -> service.reportVehicleFailure("staff", 123, "Phanh kêu", "HIGH"));
        verifyNoInteractions(incidents);
        verify(maintenances, never()).openMaintenance(any(), any(), any(), any());
        assertEquals("Booked", rental.getVehicle().getVehicleStatus());
    }

    // ==================== BR43: chỉ thao tác đơn thuộc trạm của Staff ====================

    @Test void searchOnlyQueriesStaffStation() {
        when(rentals.searchPickup(eq(1), any(), any(), any(), any())).thenReturn(List.of());
        assertTrue(service.search("staff", "", null).isEmpty());
        verify(rentals).searchPickup(1, "", null, null, null);
    }

    @Test void everyActionOnAnotherStationOrderIsRejectedWithoutSideEffects() {
        var other = new Station();
        other.setStationId(2);
        when(staffProfile.getStation()).thenReturn(other);
        when(rentals.findPickupDetail(123)).thenReturn(Optional.of(rental));
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        rental.setStartAt(now.minusHours(3));

        List<org.junit.jupiter.api.function.Executable> actions = List.of(
                () -> service.detail("staff", 123),
                this::confirm,
                () -> service.markNoShow("staff", 123),
                () -> service.verifyLicense("staff", 123, new DrivingLicenseForm()),
                () -> service.rejectForLicense("staff", 123, "MISMATCH", null),
                () -> service.reportVehicleFailure("staff", 123, "Phanh kêu", "HIGH"));
        for (var action : actions) {
            assertEquals("Đơn không thuộc trạm của bạn.", assertThrows(IllegalArgumentException.class, action).getMessage());
        }
        assertEquals("BOOKED", rental.getStatus());
        assertEquals(DrivingLicense.UNVERIFIED, license.getVerificationStatus());
        verify(em, never()).persist(any());
        verifyNoInteractions(images, licenseService, incidents);
    }

    @Test void staffWithoutStationIsRejected() {
        when(staffProfile.getStation()).thenReturn(null);
        var error = assertThrows(IllegalArgumentException.class, () -> service.search("staff", "", null));
        assertEquals("Tài khoản nhân viên chưa được phân công trạm.", error.getMessage());
        assertThrows(IllegalArgumentException.class, () -> service.markNoShow("staff", 123));
        verifyNoInteractions(rentals);
    }

    @Test void vehicleFailureNeedsDescriptionAndSeverity() {
        assertThrows(IllegalArgumentException.class, () -> service.reportVehicleFailure("staff", 123, "  ", "HIGH"));
        assertThrows(IllegalArgumentException.class, () -> service.reportVehicleFailure("staff", 123, "Phanh kêu", "X"));
        verifyNoInteractions(incidents);
    }

    // ==================== GPLX tại trạm ====================

    @Test void confirmIsBlockedOnServerWhenLicenseNotVerified() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        var error = assertThrows(IllegalArgumentException.class, this::confirm);
        assertTrue(error.getMessage().contains("chưa được xác minh"));
        when(licenses.findByCustomer_Account_Email("customer")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, this::confirm);
        assertEquals("BOOKED", rental.getStatus());
    }

    @Test void verifyLicenseDelegatesAndRecordsHistory() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        var licenseForm = new DrivingLicenseForm();
        service.verifyLicense("staff", 123, licenseForm);
        verify(licenseService).verifyAtStation("staff", rental.getCustomer(), license, licenseForm, rental.getEndAt().toLocalDate());
        var history = ArgumentCaptor.forClass(RentalHistory.class);
        verify(em).persist(history.capture());
        assertEquals("STAFF_LICENSE_VERIFIED", org.springframework.test.util.ReflectionTestUtils.getField(history.getValue(), "reason"));
        assertEquals("BOOKED", rental.getStatus());
    }

    @Test void alreadyVerifiedLicenseNeedsNoStationCheck() {
        assertThrows(IllegalArgumentException.class, () -> service.verifyLicense("staff", 123, new DrivingLicenseForm()));
        assertThrows(IllegalArgumentException.class, () -> service.rejectForLicense("staff", 123, "MISMATCH", null));
        verifyNoInteractions(licenseService);
        assertEquals("BOOKED", rental.getStatus());
    }

    @Test void rejectForLicenseCancelsWithoutRefundAndFreesVehicle() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        service.rejectForLicense("staff", 123, "MISMATCH", " Ảnh khác người ");
        assertEquals("CANCELLED", rental.getStatus());
        assertEquals("Available", rental.getVehicle().getVehicleStatus());
        assertEquals(DrivingLicense.REJECTED, license.getVerificationStatus());
        var history = ArgumentCaptor.forClass(Object.class);
        verify(em, times(2)).persist(history.capture());
        assertTrue(history.getAllValues().stream().filter(RentalHistory.class::isInstance).map(RentalHistory.class::cast)
                .anyMatch(h -> org.springframework.test.util.ReflectionTestUtils.getField(h, "reason").equals("STAFF_REJECTED_LICENSE – GPLX không khớp hồ sơ – Ảnh khác người")));
    }

    @Test void noLicenseReasonKeepsLicenseStatusAndUnknownReasonIsRejected() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        assertThrows(IllegalArgumentException.class, () -> service.rejectForLicense("staff", 123, "OTHER", null));
        assertEquals("BOOKED", rental.getStatus());
        service.rejectForLicense("staff", 123, "NO_LICENSE", null);
        assertEquals("CANCELLED", rental.getStatus());
        assertEquals(DrivingLicense.UNVERIFIED, license.getVerificationStatus());
    }

    @Test void noShowOnlyAfterTwoHoursFromPickupAndFreesVehicle() {
        rental.setStartAt(now.minusHours(2).plusMinutes(1));
        assertThrows(IllegalArgumentException.class, () -> service.markNoShow("staff", 123));
        assertEquals("BOOKED", rental.getStatus());
        assertEquals("Booked", rental.getVehicle().getVehicleStatus());

        rental.setStartAt(now.minusHours(2));
        service.markNoShow("staff", 123);
        assertEquals("NO_SHOW", rental.getStatus());
        assertEquals("Available", rental.getVehicle().getVehicleStatus());
    }

    private void confirm() {
        new TransactionTemplate(transactions).executeWithoutResult(status -> service.confirm("staff", 123, List.of(), form));
    }

    @Test void savesReportWithActualStaffProfileAndFolderAlongWithRentalStatus() {
        confirm();
        var values = ArgumentCaptor.forClass(Object.class);
        verify(em, times(3)).persist(values.capture());
        HandoverReport report = values.getAllValues().stream().filter(HandoverReport.class::isInstance)
                .map(HandoverReport.class::cast).findFirst().orElseThrow();
        assertSame(rental, report.getRental());
        assertEquals(99, report.getStaff().getStaffId());
        assertEquals("handover-images/don-123", report.getImageFolder());
        assertEquals(now, report.getHandedOverAt());
        assertEquals(new BigDecimal("88.50"), report.getBatteryLevel());
        assertEquals("Nội thất tốt", report.getInteriorCondition());
        assertEquals("Ngoại thất tốt", report.getExteriorCondition());
        assertEquals("Ghi chú", report.getNotes());
        assertEquals("RENTED", rental.getStatus());
        assertEquals("Rented", rental.getVehicle().getVehicleStatus());
        verify(images, never()).deleteImages(any());
    }

    @Test void freeRentalWithoutPaymentCanBeHandedOver() {
        rental.setTotalAmount(BigDecimal.ZERO);
        when(payments.isRentalPaid(123)).thenReturn(false);
        confirm();
        assertEquals("RENTED", rental.getStatus());
    }

    @Test void paidCheckStillBlocksNonFreeRental() {
        rental.setTotalAmount(new BigDecimal("1200000"));
        when(payments.isRentalPaid(123)).thenReturn(false);
        assertThrows(IllegalArgumentException.class, this::confirm);
        assertEquals("BOOKED", rental.getStatus());
    }

    @Test void failedReportInsertRollsBackAndCleansOnlyUploadedImages() {
        doThrow(new DataIntegrityViolationException("Test report insert failure")).when(em).persist(isA(HandoverReport.class));
        doAnswer(call -> { assertEquals(1, transactions.rollbacks); return null; }).when(images).deleteImages(uploadedIds);
        assertThrows(DataIntegrityViolationException.class, this::confirm);
        assertEquals("BOOKED", rental.getStatus());
        verify(images).deleteImages(uploadedIds);
    }

    @Test void existingReportPreventsAnotherUploadAndAnotherReport() {
        when(rentals.findPickupHandoverIds(123)).thenReturn(List.of(14));
        assertThrows(IllegalArgumentException.class, this::confirm);
        verifyNoInteractions(images);
        verify(em, never()).persist(any());
    }

    @Test void missingStaffProfileOrInvalidFormDoesNotUpload() {
        when(staffProfiles.findByAccount_Email("staff")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, this::confirm);
        verifyNoInteractions(images);
        form.setBatteryLevel(new BigDecimal("100.01"));
        assertThrows(IllegalArgumentException.class, this::confirm);
        form.setBatteryLevel(BigDecimal.TEN);
        form.setInteriorCondition(" ");
        assertThrows(IllegalArgumentException.class, this::confirm);
        verify(em, never()).persist(any());
    }

    @Test void failedUploadNeverCreatesReportOrChangesRental() {
        when(images.uploadImages(123, List.of())).thenThrow(new IllegalArgumentException("Upload failed"));
        assertThrows(IllegalArgumentException.class, this::confirm);
        assertEquals("BOOKED", rental.getStatus());
        verify(em, never()).persist(any());
    }

    private static class TestTransactions extends AbstractPlatformTransactionManager {
        int rollbacks;
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction, TransactionDefinition definition) { }
        @Override protected void doCommit(DefaultTransactionStatus status) { }
        @Override protected void doRollback(DefaultTransactionStatus status) { rollbacks++; }
    }
}
