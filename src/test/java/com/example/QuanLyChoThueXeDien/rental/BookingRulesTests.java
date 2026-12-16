package com.example.QuanLyChoThueXeDien.rental;

import com.example.QuanLyChoThueXeDien.auth.entities.CustomerProfile;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.pricing.entities.RentalPrice;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import com.example.QuanLyChoThueXeDien.rental.dtos.BookingForm;
import com.example.QuanLyChoThueXeDien.rental.entities.*;
import com.example.QuanLyChoThueXeDien.rental.services.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BookingRulesTests {
    final LocalDateTime start = LocalDateTime.of(2030, 1, 2, 8, 0);

    @Test void minimumSixHoursAndOnlyPositiveDuration() {
        var under = assertThrows(IllegalArgumentException.class,
            () -> RentalQuoteService.rentalDuration(start, start.plusHours(5).plusMinutes(59)));
        assertEquals("Thời gian thuê tối thiểu là 6 giờ.", under.getMessage());
        assertEquals("Giờ trả phải sau giờ nhận.", assertThrows(IllegalArgumentException.class,
            () -> RentalQuoteService.rentalDuration(start, start)).getMessage());
    }

    // Bảng ví dụ với giá 850.000 đ/ngày: {phút thuê, ngày, giờ lẻ, có làm tròn, tiền thuê}
    @Test void billByDaysPlusExtraHours() {
        long[][] cases = {
            {6 * 60, 0, 6, 0, 212_500}, {23 * 60, 0, 23, 0, 814_583}, {24 * 60, 1, 0, 0, 850_000},
            {28 * 60, 1, 4, 0, 991_667}, {28 * 60 + 10, 1, 5, 1, 1_027_083}, {36 * 60, 1, 12, 0, 1_275_000}};
        for (long[] c : cases) {
            var d = RentalQuoteService.rentalDuration(start, start.plusMinutes(c[0]));
            assertEquals(c[1], d.days()); assertEquals(c[2], d.extraHours()); assertEquals(c[3] == 1, d.roundedUp());
            assertEquals(new BigDecimal(c[4]), RentalQuoteService.amounts(new BigDecimal("850000"), d.totalHours(), BigDecimal.ZERO).totalAmount());
        }
        assertTrue(RentalQuoteService.rentalDuration(start, start.plusHours(24).plusNanos(1)).roundedUp());
    }

    @Test void priceExampleAndHalfUpRounding() {
        var price = RentalQuoteService.amounts(new BigDecimal("1200000"), 48, new BigDecimal("10"));
        assertEquals(new BigDecimal("2400000"), price.rentalAmount());
        assertEquals(new BigDecimal("240000"), price.discountAmount());
        assertEquals(new BigDecimal("2160000"), price.totalAmount());
        assertEquals(new BigDecimal("1"), RentalQuoteService.amounts(new BigDecimal("5"), 24, new BigDecimal("10")).discountAmount());
        assertThrows(IllegalArgumentException.class, () -> RentalQuoteService.amounts(BigDecimal.TEN, 24, new BigDecimal("101")));
    }

    @Test void missingOrAmbiguousPricesFail() {
        RentalPrice price = new RentalPrice(); price.setDailyRate(BigDecimal.TEN);
        assertThrows(IllegalArgumentException.class, () -> RentalQuoteService.requireRate(List.of()));
        assertThrows(IllegalArgumentException.class, () -> RentalQuoteService.requireRate(List.of(price, price)));
        price.setDailyRate(BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, () -> RentalQuoteService.requireRate(List.of(price)));
    }

    @Test void pendingExpiresAtExactDeadlineWithoutScheduler() {
        Rental rental = new Rental(); rental.setStatus("PENDING_PAYMENT"); rental.setHoldExpiresAt(start.plusMinutes(15));
        assertTrue(rental.hasActiveHold(start.plusMinutes(15).minusNanos(1)));
        assertFalse(rental.hasActiveHold(start.plusMinutes(15)));
        rental.setStatus("CANCELLED"); assertFalse(rental.hasActiveHold(start));
    }

    @Test void bookingNeedsPhoneButNotAVerifiedLicense() {
        CustomerProfile customer = new CustomerProfile(); customer.setPhone("0900000000");
        DrivingLicense license = new DrivingLicense(); license.setLicenseClass("B"); license.setExpiryDate(start.toLocalDate());
        assertNull(BookingService.bookingEligibility(customer, null, start));
        for (String status : List.of(DrivingLicense.UNVERIFIED, DrivingLicense.REJECTED)) {
            license.setVerificationStatus(status);
            assertNull(BookingService.bookingEligibility(customer, license, start.plusDays(5)));
        }
        license.setVerificationStatus(DrivingLicense.VERIFIED);
        assertNull(BookingService.bookingEligibility(customer, license, start.toLocalDate().atTime(23, 59, 59)));
        assertEquals("GPLX đã xác minh của bạn hết hạn trước ngày trả xe. Vui lòng cập nhật GPLX mới.",
            BookingService.bookingEligibility(customer, license, start.plusDays(1)));
        customer.setPhone(" "); assertNotNull(BookingService.bookingEligibility(customer, null, start));
    }

    @Test void pickupNeedsVerifiedClassBLicenseCoveringEndDate() {
        DrivingLicense license = new DrivingLicense(); license.setLicenseClass("B");
        license.setVerificationStatus(DrivingLicense.VERIFIED); license.setExpiryDate(start.toLocalDate());
        assertNull(BookingService.pickupLicenseError(license, start.toLocalDate().atTime(23, 59, 59)));
        assertNotNull(BookingService.pickupLicenseError(license, start.plusDays(1)));
        assertNotNull(BookingService.pickupLicenseError(null, start));
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        assertNotNull(BookingService.pickupLicenseError(license, start));
        license.setVerificationStatus(DrivingLicense.VERIFIED); license.setLicenseClass("A");
        assertNotNull(BookingService.pickupLicenseError(license, start));
    }

    @Test void rejectInvalidTimeAndReadBusinessTimezone() {
        BookingForm f = new BookingForm(); f.setStationId(1); f.setStartAt(start); f.setEndAt(start.plusHours(5));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateTime(f, start));
        f.setEndAt(start.plusHours(6));
        assertDoesNotThrow(() -> BookingService.validateTime(f, start));
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateTime(f, start.plusSeconds(1)));
        f.setEndAt(start); assertThrows(IllegalArgumentException.class, () -> BookingService.validateTime(f, start));
        var clock = new RentalClock(Clock.fixed(Instant.parse("2030-01-02T01:00:00Z"), ZoneOffset.UTC));
        assertEquals(start, clock.now());
    }

    @Test void invalidCouponCannotSilentlyDisappear() {
        Coupon coupon = mock(Coupon.class);
        when(coupon.getStatus()).thenReturn("ACTIVE"); when(coupon.getStartsAt()).thenReturn(start.minusDays(1));
        when(coupon.getEndsAt()).thenReturn(start.plusDays(1)); when(coupon.getRemainingQuantity()).thenReturn(1);
        when(coupon.getPercent()).thenReturn(BigDecimal.TEN);
        assertDoesNotThrow(() -> BookingService.validateCoupon(coupon, start));
        when(coupon.getRemainingQuantity()).thenReturn(0);
        assertThrows(IllegalArgumentException.class, () -> BookingService.validateCoupon(coupon, start));
        assertNull(BookingService.normalizeCoupon("  "));
        assertEquals("SALE", BookingService.normalizeCoupon(" SALE "));
    }
}
