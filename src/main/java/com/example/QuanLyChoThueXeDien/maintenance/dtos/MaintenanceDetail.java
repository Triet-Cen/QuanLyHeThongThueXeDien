package com.example.QuanLyChoThueXeDien.maintenance.dtos;

import com.example.QuanLyChoThueXeDien.maintenance.entities.VehicleMaintenance;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;

import java.util.List;


public record MaintenanceDetail(VehicleMaintenance maintenance, List<Rental> bookedRentals) {
}
