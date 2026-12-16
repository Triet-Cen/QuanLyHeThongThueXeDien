package com.example.QuanLyChoThueXeDien.rental.dtos;

import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.rental.services.BookingService;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

@Getter
@Builder
public class PickupRentalDTO {

    private Integer rentalId;

    private String customerName;
    private String email;
    private String phone;

    private String vehicleModel;
    private String licensePlate;
    private BigDecimal batteryLevel;
    private String vehicleStatus;

    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String stationName;

    private String status;

    // GPLX: licenseError == null nghĩa là đủ điều kiện giao xe.
    private String licenseError;
    private Integer licenseId;
    private String licenseStatus;
    private String licenseNumber;
    private LocalDate licenseIssueDate;
    private LocalDate licenseExpiry;
    private LocalDateTime licenseVerifiedAt;
    private String licenseVerifiedBy;
    private boolean hasLicenseImage;

    public boolean isBooked() {
        return "BOOKED".equalsIgnoreCase(status);
    }

    public boolean isLicenseVerified() {
        return licenseError == null;
    }

    public String getLicenseNumberMasked() {
        if (licenseNumber == null) return null;
        int keep = Math.min(4, licenseNumber.length());
        return "*".repeat(licenseNumber.length() - keep) + licenseNumber.substring(licenseNumber.length() - keep);
    }

    public static PickupRentalDTO from(Rental rental, DrivingLicense license) {
        var customer = rental.getCustomer();
        var vehicle = rental.getVehicle();

        return PickupRentalDTO.builder()
                .rentalId(rental.getRentalId())
                .customerName(customer.getFullName())
                .email(customer.getAccount().getEmail())
                .phone(customer.getPhone())
                .vehicleModel(vehicle.getVehicleModel().getModelName())
                .licensePlate(vehicle.getLicensePlate())
                .batteryLevel(vehicle.getBatteryLevel())
                .vehicleStatus(vehicle.getVehicleStatus())
                .startAt(rental.getStartAt())
                .endAt(rental.getEndAt())
                .stationName(rental.getPickupStation().getStationName())
                .status(rental.getStatus().toUpperCase(Locale.ROOT))
                .licenseError(BookingService.pickupLicenseError(license, rental.getEndAt()))
                .licenseId(license == null ? null : license.getLicenseId())
                .licenseStatus(license == null ? null : license.getVerificationStatus())
                .licenseNumber(license == null ? null : license.getLicenseNumber())
                .licenseIssueDate(license == null ? null : license.getIssueDate())
                .licenseExpiry(license == null ? null : license.getExpiryDate())
                .licenseVerifiedAt(license == null ? null : license.getVerifiedAt())
                .licenseVerifiedBy(license == null || license.getVerifiedBy() == null ? null : license.getVerifiedBy().getFullName())
                .hasLicenseImage(license != null && license.getImagePath() != null)
                .build();
    }
}
