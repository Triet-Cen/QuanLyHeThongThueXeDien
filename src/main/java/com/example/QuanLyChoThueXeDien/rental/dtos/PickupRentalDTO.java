package com.example.QuanLyChoThueXeDien.rental.dtos;

import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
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

    public boolean isBooked() {
        return "BOOKED".equalsIgnoreCase(status);
    }

    public static PickupRentalDTO from(Rental rental) {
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
                .build();
    }
}