package com.example.QuanLyChoThueXeDien.search.dtos;

import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import java.math.BigDecimal;

public record VehicleSearchCard(
        Integer vehicleId,
        String licensePlate,
        String modelName,
        String imageUrl,
        String brand,
        Integer seatCount,
        String categoryName,
        String stationName,
        long modelVehiclesLeft,
        BigDecimal dailyRate,
        RentalQuoteService.RentalDuration duration,
        BigDecimal estimatedAmount,
        String priceError
) {}
