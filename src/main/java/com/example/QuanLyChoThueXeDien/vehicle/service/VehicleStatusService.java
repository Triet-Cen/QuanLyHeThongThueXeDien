package com.example.QuanLyChoThueXeDien.vehicle.service;

import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;


@Service
@RequiredArgsConstructor
public class VehicleStatusService {
    private final VehicleMaintenanceRepository maintenances;
    private final RentalRepository rentals;


    public String recalculateVehicleStatus(Vehicle vehicle, Integer excludedRentalId) {
        Integer vehicleId = vehicle.getVehicleId();
        boolean openMaintenance = !maintenances.findOpenMaintenanceIdsForPickup(vehicleId).isEmpty();
        List<String> otherStatuses = rentals.findOtherPickupStatuses(vehicleId, excludedRentalId);

        String status;
        if (otherStatuses.contains("RENTED")) {
            status = "Rented";
        } else if (openMaintenance) {
            status = "Maintenance";
        } else if (otherStatuses.contains("BOOKED")) {
            status = "Booked";
        } else {
            status = "Available";
        }
        vehicle.setVehicleStatus(status);
        return status;
    }
}
