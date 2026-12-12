package com.example.QuanLyChoThueXeDien.rental.services;

import java.time.LocalTime;

/** Khung giờ trạm giao và nhận xe, tính cả hai đầu mốc. Đổi giờ thì sửa cả OPEN trong rental-picker.js. */
public final class RentalHours {
    public static final LocalTime MORNING_OPEN = LocalTime.of(7, 30);
    public static final LocalTime MORNING_CLOSE = LocalTime.of(11, 30);
    public static final LocalTime AFTERNOON_OPEN = LocalTime.of(13, 0);
    public static final LocalTime AFTERNOON_CLOSE = LocalTime.of(17, 0);
    public static final String MESSAGE = "Trạm chỉ giao và nhận xe từ 07:30 đến 11:30 và từ 13:00 đến 17:00.";

    private RentalHours() {}

    public static boolean isWithinOpeningHours(LocalTime time) {
        return !time.isBefore(MORNING_OPEN) && !time.isAfter(MORNING_CLOSE)
            || !time.isBefore(AFTERNOON_OPEN) && !time.isAfter(AFTERNOON_CLOSE);
    }
}
