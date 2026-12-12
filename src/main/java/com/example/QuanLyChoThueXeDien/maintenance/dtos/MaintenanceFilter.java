package com.example.QuanLyChoThueXeDien.maintenance.dtos;

import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;


public record MaintenanceFilter(
        String status,
        Integer stationId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
        String keyword
) {
    public static final String OPEN = "OPEN";

    public static MaintenanceFilter openOnly() {
        return new MaintenanceFilter(OPEN, null, null, null, null);
    }
}
