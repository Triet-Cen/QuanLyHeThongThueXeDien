package com.example.QuanLyChoThueXeDien.returning;

import com.example.QuanLyChoThueXeDien.returning.services.LateFeeCalculator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Số liệu lấy từ bảng ví dụ mục 5.3 của PLAN_Tra_Xe_Va_Xu_Ly_Phat_Sinh.md.
class LateFeeCalculatorTests {
    private static final LocalDateTime DUE = LocalDateTime.of(2026, 12, 7, 10, 0);

    @Test
    void lateHoursRoundUpByHour() {
        assertEquals(0, LateFeeCalculator.lateHours(DUE, DUE.minusMinutes(1)));
        assertEquals(0, LateFeeCalculator.lateHours(DUE, DUE));
        assertEquals(1, LateFeeCalculator.lateHours(DUE, DUE.plusSeconds(1)));
        assertEquals(1, LateFeeCalculator.lateHours(DUE, DUE.plusHours(1)));
        assertEquals(2, LateFeeCalculator.lateHours(DUE, DUE.plusHours(1).plusSeconds(1)));
        assertEquals(26, LateFeeCalculator.lateHours(DUE, DUE.plusDays(1).plusHours(1).plusMinutes(1)));
    }

    @Test
    void lateFeeUsesBookedRateAndHalfUp() {
        BigDecimal rate = new BigDecimal("1200000");
        assertEquals(new BigDecimal("50000"), LateFeeCalculator.lateFee(rate, 1));
        assertEquals(new BigDecimal("1300000"), LateFeeCalculator.lateFee(rate, 26));
        assertEquals(new BigDecimal("4167"), LateFeeCalculator.lateFee(new BigDecimal("100000"), 1));
        assertEquals(new BigDecimal("8333"), LateFeeCalculator.lateFee(new BigDecimal("100000"), 2));
        assertEquals(new BigDecimal("4168"), LateFeeCalculator.lateFee(new BigDecimal("100020"), 1));
        assertEquals(BigDecimal.ZERO, LateFeeCalculator.lateFee(rate, 0));
    }
}
