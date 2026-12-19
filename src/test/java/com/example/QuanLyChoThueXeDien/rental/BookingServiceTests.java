package com.example.QuanLyChoThueXeDien.rental;

import com.example.QuanLyChoThueXeDien.auth.entities.*;
import com.example.QuanLyChoThueXeDien.auth.repositories.*;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.repositories.DrivingLicenseRepository;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import com.example.QuanLyChoThueXeDien.rental.dtos.*;
import com.example.QuanLyChoThueXeDien.rental.entities.*;
import com.example.QuanLyChoThueXeDien.rental.repositories.*;
import com.example.QuanLyChoThueXeDien.rental.services.*;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.category.entities.VehicleCategory;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BookingServiceTests {
    AccountRepository accounts; CustomerProfileRepository customers; DrivingLicenseRepository licenses;
    VehicleRepository vehicles; RentalRepository rentals; CouponRepository coupons;
    RentalQuoteService pricing; EntityManager em; BookingService service;
    VehicleStatusService vehicleStatuses; VehicleMaintenanceRepository maintenances; RentalRefundService refunds;
    Account account; CustomerProfile customer; DrivingLicense license; Vehicle vehicle; BookingForm form;
    final LocalDateTime now = LocalDateTime.of(2030, 1, 1, 8, 0);

    @BeforeEach void setup() {
        accounts = mock(AccountRepository.class); customers = mock(CustomerProfileRepository.class);
        licenses = mock(DrivingLicenseRepository.class); vehicles = mock(VehicleRepository.class);
        rentals = mock(RentalRepository.class); coupons = mock(CouponRepository.class);
        pricing = mock(RentalQuoteService.class); em = mock(EntityManager.class);
        service = new BookingService(accounts, customers, licenses, vehicles, rentals, coupons, pricing,
            new RentalClock(Clock.fixed(now.atZone(RentalClock.ZONE).toInstant(), RentalClock.ZONE)), em,
            vehicleStatuses = mock(VehicleStatusService.class), maintenances = mock(VehicleMaintenanceRepository.class),
            refunds = mock(RentalRefundService.class));
        account = new Account(); account.setAccountId(1); account.setEmail("a"); account.setRole("CUSTOMER"); account.setStatus("ACTIVE");
        customer = new CustomerProfile(); customer.setCustomerId(1); customer.setAccount(account); customer.setPhone("0900000000");
        license = new DrivingLicense(); license.setLicenseClass("B"); license.setVerificationStatus(DrivingLicense.VERIFIED);
        license.setExpiryDate(now.toLocalDate().plusYears(1));
        Station station = new Station(); station.setStationId(1); station.setStationStatus("ACTIVE"); station.setStationName("Trạm A");
        VehicleCategory category = new VehicleCategory(); category.setCategoryId(1);
        VehicleModel model = mock(VehicleModel.class); when(model.getModelId()).thenReturn(1); when(model.getCategory()).thenReturn(category);
        when(model.getModelStatus()).thenReturn("ACTIVE"); when(model.getModelName()).thenReturn("Xe X");
        vehicle = new Vehicle(); vehicle.setVehicleId(1); vehicle.setVehicleModel(model); vehicle.setStation(station);
        form = new BookingForm(); form.setVehicleId(1); form.setStationId(1); form.setStartAt(now.plusDays(1)); form.setEndAt(now.plusDays(2));
        when(accounts.findByEmail("a")).thenReturn(Optional.of(account));
        when(customers.findByAccount_Email("a")).thenReturn(Optional.of(customer));
        when(licenses.findByCustomer_Account_Email("a")).thenReturn(Optional.of(license));
        when(vehicles.findForUpdate(1)).thenReturn(Optional.of(vehicle));
        when(pricing.dailyRate(anyInt(), any())).thenReturn(new BigDecimal("1200000"));
        when(rentals.saveAndFlush(any())).thenAnswer(i -> { Rental r = i.getArgument(0); r.setRentalId(8); return r; });
    }

    BookingQuote accepted(BigDecimal rate) {
        return new BookingQuote(form.copy(), "51A-000.01", "Xe X", null, null, "Trạm A", RentalQuoteService.rentalDuration(form.getStartAt(), form.getEndAt()), rate, BigDecimal.ZERO,
            RentalQuoteService.amounts(rate, 24, BigDecimal.ZERO), null, false, now);
    }

    @Test void createsSnapshotsAndOriginalDeadlineWithoutChangingVehicle() {
        assertEquals(8, service.create("a", accepted(new BigDecimal("1200000"))));
        var captor = org.mockito.ArgumentCaptor.forClass(Rental.class); verify(rentals).saveAndFlush(captor.capture());
        Rental r = captor.getValue(); assertEquals("PENDING_PAYMENT", r.getStatus());
        assertEquals(now.plusMinutes(15), r.getHoldExpiresAt()); assertEquals(new BigDecimal("1200000"), r.getTotalAmount());
        assertEquals("Available", vehicle.getVehicleStatus()); verify(em, times(2)).persist(any());
    }

    @Test void fullDiscountOrderIsBookedImmediatelyAndConsumesCoupon() {
        Coupon coupon = mock(Coupon.class);
        when(coupon.getStatus()).thenReturn("ACTIVE"); when(coupon.getPercent()).thenReturn(BigDecimal.valueOf(100));
        when(coupon.getStartsAt()).thenReturn(now.minusDays(1)); when(coupon.getEndsAt()).thenReturn(now.plusDays(9));
        when(coupon.getRemainingQuantity()).thenReturn(5);
        when(coupons.findForUpdate("FREE")).thenReturn(Optional.of(coupon));
        form.setCouponCode("FREE");
        BigDecimal rate = new BigDecimal("1200000");
        BookingQuote free = new BookingQuote(form.copy(), "51A-000.01", "Xe X", null, null, "Trạm A",
            RentalQuoteService.rentalDuration(form.getStartAt(), form.getEndAt()), rate, BigDecimal.valueOf(100),
            RentalQuoteService.amounts(rate, 24, BigDecimal.valueOf(100)), null, false, now);

        assertEquals(8, service.create("a", free));

        var captor = org.mockito.ArgumentCaptor.forClass(Rental.class); verify(rentals, times(2)).saveAndFlush(captor.capture());
        Rental r = captor.getValue();
        assertEquals("BOOKED", r.getStatus()); assertEquals(0, r.getTotalAmount().signum());
        verify(coupon).consumeReservedUse(); verify(vehicleStatuses).recalculateVehicleStatus(vehicle, null);
        verify(em, times(2)).persist(any(RentalHistory.class));
        var notification = org.mockito.ArgumentCaptor.forClass(BookingNotification.class);
        verify(em).persist(notification.capture());
        assertEquals("Đặt xe thành công", org.springframework.test.util.ReflectionTestUtils.getField(notification.getValue(), "title"));
    }

    @Test void missingQuoteIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> service.create("a", null));
        verify(rentals, never()).saveAndFlush(any());
    }

    @Test void scheduleConflictIsRejectedEvenWithValidQuote() {
        when(rentals.conflicting(eq(1), any(), any(), any())).thenReturn(List.of(new Rental()));
        var error = assertThrows(IllegalArgumentException.class, () -> service.create("a", accepted(new BigDecimal("1200000"))));
        assertTrue(error.getMessage().contains("giữ chỗ chờ thanh toán"));
        verify(rentals, never()).saveAndFlush(any());
    }

    @Test void inactiveAndWrongRoleCannotCreate() {
        account.setStatus("INACTIVE");
        assertThrows(ResponseStatusException.class, () -> service.create("a", accepted(BigDecimal.TEN)));
        account.setStatus("ACTIVE"); account.setRole("STAFF");
        assertThrows(ResponseStatusException.class, () -> service.create("a", accepted(BigDecimal.TEN)));
        verify(rentals, never()).saveAndFlush(any());
    }

    @Test void customerWithoutVerifiedLicenseCanStillBook() {
        when(licenses.findByCustomer_Account_Email("a")).thenReturn(Optional.empty());
        assertEquals(8, service.create("a", accepted(new BigDecimal("1200000"))));
        when(licenses.findByCustomer_Account_Email("a")).thenReturn(Optional.of(license));
        for (String status : java.util.List.of(DrivingLicense.UNVERIFIED, DrivingLicense.REJECTED)) {
            license.setVerificationStatus(status);
            assertEquals(8, service.create("a", accepted(new BigDecimal("1200000"))));
        }
    }

    @Test void changingLicenseOrPriceAfterQuoteBlocksCreation() {
        license.setExpiryDate(form.getEndAt().toLocalDate().minusDays(1));
        assertThrows(IllegalArgumentException.class, () -> service.create("a", accepted(new BigDecimal("1200000"))));
        license.setExpiryDate(now.toLocalDate().plusYears(1));
        assertThrows(IllegalArgumentException.class, () -> service.create("a", accepted(BigDecimal.TEN)));
        verify(rentals, never()).saveAndFlush(any());
    }

    @Test void failureWritingHistoryIsPropagatedForTransactionRollback() {
        doThrow(new IllegalStateException("write failed")).when(em).persist(any(RentalHistory.class));
        assertThrows(IllegalStateException.class, () -> service.create("a", accepted(new BigDecimal("1200000"))));
    }

    @Test void exactDeadlineCancelsOnlyOnceAndPreservesVehicleState() {
        Rental rental = new Rental(); rental.setRentalId(8); rental.setCustomer(customer); rental.setVehicle(vehicle);
        rental.setPickupStation(vehicle.getStation()); rental.setStatus("PENDING_PAYMENT"); rental.setHoldExpiresAt(now);
        vehicle.setVehicleStatus("Booked"); when(rentals.findById(8)).thenReturn(Optional.of(rental));
        service.view("a", 8); service.view("a", 8);
        assertEquals("CANCELLED", rental.getStatus()); assertEquals("Booked", vehicle.getVehicleStatus());
        verify(em, times(2)).persist(any());
    }

    @Test void anotherCustomersOrderIsNotExposedOrCancelled() {
        Account other = new Account(); other.setAccountId(2);
        CustomerProfile owner = new CustomerProfile(); owner.setAccount(other);
        Rental rental = new Rental(); rental.setCustomer(owner); when(rentals.findById(8)).thenReturn(Optional.of(rental));
        assertThrows(ResponseStatusException.class, () -> service.cancel("a", 8));
        verifyNoInteractions(vehicles); verify(em, never()).persist(any());
    }

    // ==================== BR41: hủy do doanh nghiệp ====================

    Rental bookedForCompanyCancel(LocalDateTime startAt) {
        Account admin = new Account(); admin.setAccountId(2); admin.setEmail("admin"); admin.setRole("ADMIN"); admin.setStatus("ACTIVE");
        when(accounts.findByEmail("admin")).thenReturn(Optional.of(admin));
        Rental rental = new Rental(); rental.setRentalId(8); rental.setCustomer(customer); rental.setVehicle(vehicle);
        rental.setPickupStation(vehicle.getStation()); rental.setStatus("BOOKED"); rental.setStartAt(startAt);
        rental.setEndAt(startAt.plusDays(1)); vehicle.setVehicleStatus("Booked");
        when(rentals.findById(8)).thenReturn(Optional.of(rental));
        when(em.createNativeQuery(anyString())).thenAnswer(call -> {
            String sql = call.getArgument(0);
            jakarta.persistence.Query query = mock(jakarta.persistence.Query.class, RETURNS_SELF);
            List<?> rows = sql.contains("giao_dich_thanh_toan") ? List.<Object>of(new Object[]{5, new BigDecimal("1200000")}) : List.of();
            doReturn(rows).when(query).getResultList();
            return query;
        });
        return rental;
    }

    @Test void companyCancelBeforePickupTimeIsRejected() {
        Rental rental = bookedForCompanyCancel(now.plusHours(1));
        when(maintenances.findOpenMaintenanceIdsForPickup(1)).thenReturn(List.of(7));
        assertThrows(IllegalArgumentException.class, () -> service.cancelByCompany("admin", 8, "Xe hỏng"));
        assertEquals("BOOKED", rental.getStatus()); verifyNoInteractions(refunds);
    }

    @Test void companyCancelWhenVehicleCanStillBeDeliveredIsRejected() {
        Rental rental = bookedForCompanyCancel(now);
        assertThrows(IllegalArgumentException.class, () -> service.cancelByCompany("admin", 8, "Xe hỏng"));
        assertEquals("BOOKED", rental.getStatus()); verifyNoInteractions(refunds);
    }

    @Test void companyCancelAtPickupWithOpenMaintenanceCancelsAndCreatesFullRefund() {
        Rental rental = bookedForCompanyCancel(now);
        when(maintenances.findOpenMaintenanceIdsForPickup(1)).thenReturn(List.of(7));
        when(refunds.createCompanyRefund(8, now)).thenReturn(Optional.of(new BigDecimal("1200000")));

        assertEquals(Optional.of(new BigDecimal("1200000")), service.cancelByCompany("admin", 8, " Xe hỏng "));

        assertEquals("CANCELLED", rental.getStatus());
        verify(vehicleStatuses).recalculateVehicleStatus(vehicle, 8);
        var persisted = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(em, atLeastOnce()).persist(persisted.capture());
        RentalHistory history = persisted.getAllValues().stream().filter(RentalHistory.class::isInstance)
            .map(RentalHistory.class::cast).findFirst().orElseThrow();
        String reason = (String) org.springframework.test.util.ReflectionTestUtils.getField(history, "reason");
        assertTrue(reason.startsWith("BR41 – Hủy do doanh nghiệp: xe đang bảo trì (phiếu BT7)"), reason);
        assertTrue(reason.endsWith("– Xe hỏng"), reason);
        assertTrue(persisted.getAllValues().stream().filter(BookingNotification.class::isInstance).anyMatch(n ->
            "Hoàn tiền do doanh nghiệp hủy đơn".equals(org.springframework.test.util.ReflectionTestUtils.getField(n, "title"))));
    }

    @Test void companyCancelWhenPreviousRentalNotReturnedIsAllowed() {
        Rental rental = bookedForCompanyCancel(now.minusMinutes(30));
        when(rentals.findOtherPickupStatuses(1, 8)).thenReturn(List.of("RENTED"));
        when(refunds.createCompanyRefund(8, now)).thenReturn(Optional.empty());
        assertTrue(service.cancelByCompany("admin", 8, "Đơn trước trả trễ").isEmpty());
        assertEquals("CANCELLED", rental.getStatus());
    }

    @Test void secondCompanyCancelDoesNothing() {
        Rental rental = bookedForCompanyCancel(now);
        rental.setStatus("CANCELLED");
        assertTrue(service.cancelByCompany("admin", 8, "Xe hỏng").isEmpty());
        verifyNoInteractions(refunds); verify(em, never()).persist(any());
    }

    @Test void onlyAdminCanCancelByCompany() {
        bookedForCompanyCancel(now);
        assertThrows(ResponseStatusException.class, () -> service.cancelByCompany("a", 8, "Xe hỏng"));
        verifyNoInteractions(refunds);
    }
}
