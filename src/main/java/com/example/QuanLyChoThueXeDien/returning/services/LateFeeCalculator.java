package com.example.QuanLyChoThueXeDien.returning.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;

public final class LateFeeCalculator {
    private static final BigDecimal HOURS_PER_DAY = BigDecimal.valueOf(24);

    private LateFeeCalculator() {
    }

    // Trễ 1 giây cũng tính 1 giờ. Không dùng toHours() rồi làm tròn vì toHours() đã bỏ phần lẻ.
    public static long lateHours(LocalDateTime scheduledReturnAt, LocalDateTime actualReturnAt) {
        if (!actualReturnAt.isAfter(scheduledReturnAt)) {
            return 0;
        }
        Duration late = Duration.between(scheduledReturnAt, actualReturnAt);
        long hours = late.toHours();
        if (!late.minusHours(hours).isZero()) {
            hours++;
        }
        return hours;
    }

    // Tính từ giá ngày đã chốt trong đơn; làm tròn một lần đến đồng, đúng 0,5 thì làm tròn lên
    public static BigDecimal lateFee(BigDecimal bookedDailyRate, long lateHours) {
        if (lateHours <= 0) {
            return BigDecimal.ZERO;
        }
        return bookedDailyRate
                .multiply(BigDecimal.valueOf(lateHours))
                .divide(HOURS_PER_DAY, 0, RoundingMode.HALF_UP);
    }
}
