package com.example.QuanLyChoThueXeDien.vehicle;

import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class VehicleStatusServiceTests {
    private final VehicleMaintenanceRepository maintenances = mock(VehicleMaintenanceRepository.class);
    private final RentalRepository rentals = mock(RentalRepository.class);
    private final VehicleStatusService service = new VehicleStatusService(maintenances, rentals);
    private final Vehicle vehicle = new Vehicle();

    @BeforeEach
    void setUp() {
        vehicle.setVehicleId(3);
        vehicle.setVehicleStatus("Maintenance");
    }

    private void given(List<String> otherRentals, boolean openMaintenance) {
        when(rentals.findOtherPickupStatuses(3, 9)).thenReturn(otherRentals);
        when(maintenances.findOpenMaintenanceIdsForPickup(3)).thenReturn(openMaintenance ? List.of(1) : List.of());
    }

    @Test
    void rentedWinsOverOpenMaintenanceAndBooked() {
        given(List.of("BOOKED", "RENTED"), true);
        assertEquals("Rented", service.recalculateVehicleStatus(vehicle, 9));
        assertEquals("Rented", vehicle.getVehicleStatus());
    }

    @Test
    void openMaintenanceWinsOverBooked() {
        given(List.of("BOOKED"), true);
        assertEquals("Maintenance", service.recalculateVehicleStatus(vehicle, 9));
    }

    @Test
    void bookedWhenNoMaintenanceAndAnotherBookedRental() {
        given(List.of("BOOKED"), false);
        assertEquals("Booked", service.recalculateVehicleStatus(vehicle, 9));
    }

    // Trạng thái Maintenance cũ không giữ xe lại khi không còn phiếu mở (đường ra sau khi hoàn tất phiếu).
    @Test
    void availableWhenNothingHoldsTheVehicle() {
        given(List.of(), false);
        assertEquals("Available", service.recalculateVehicleStatus(vehicle, 9));
        assertEquals("Available", vehicle.getVehicleStatus());
    }

    @Test
    void nullExcludedRentalIsPassedThrough() {
        when(rentals.findOtherPickupStatuses(3, null)).thenReturn(List.of("BOOKED"));
        when(maintenances.findOpenMaintenanceIdsForPickup(3)).thenReturn(List.of());
        assertEquals("Booked", service.recalculateVehicleStatus(vehicle, null));
    }
}
