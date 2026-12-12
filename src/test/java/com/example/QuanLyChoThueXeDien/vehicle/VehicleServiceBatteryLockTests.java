package com.example.QuanLyChoThueXeDien.vehicle;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelService;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.station.services.StationService;
import com.example.QuanLyChoThueXeDien.vehicle.dtos.VehicleForm;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VehicleServiceBatteryLockTests {
    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final VehicleModelService models = mock(VehicleModelService.class);
    private final StationService stations = mock(StationService.class);
    private final VehicleService service = new VehicleService(vehicles, models, stations);
    private final Vehicle vehicle = new Vehicle();
    private final VehicleForm form = new VehicleForm();

    @BeforeEach
    void setUp() {
        VehicleModel model = mock(VehicleModel.class);
        when(model.getModelId()).thenReturn(1);
        Station station = new Station();
        station.setStationId(2);

        vehicle.setVehicleId(3);
        vehicle.setVehicleModel(model);
        vehicle.setStation(station);
        vehicle.setLicensePlate("51A-12345");
        vehicle.setBatteryLevel(new BigDecimal("40.00"));
        vehicle.setVehicleStatus("Maintenance");

        when(vehicles.findByVehicleId(3)).thenReturn(Optional.of(vehicle));
        when(vehicles.findByLicensePlate("51A-12345")).thenReturn(Optional.of(vehicle));
        when(models.findForEdit(1)).thenReturn(Optional.of(model));
        when(stations.findById(2)).thenReturn(Optional.of(station));

        form.setModelId(1);
        form.setStationId(2);
        form.setLicensePlate("51A-12345");
        form.setColor("Trắng");
    }

    @Test
    void maintenanceVehicleCannotChangeBatteryFromVehicleForm() {
        form.setBatteryLevel(new BigDecimal("100"));
        assertThrows(IllegalArgumentException.class, () -> service.save(3, form));
        assertEquals(new BigDecimal("40.00"), vehicle.getBatteryLevel());
        verify(vehicles, never()).saveAndFlush(any());
    }

    @Test
    void maintenanceVehicleCanStillEditOtherFieldsWithSameBattery() {
        form.setBatteryLevel(new BigDecimal("40"));
        assertTrue(service.save(3, form));
        assertEquals("Trắng", vehicle.getColor());
    }

    @Test
    void availableVehicleCanChangeBattery() {
        vehicle.setVehicleStatus("Available");
        form.setBatteryLevel(new BigDecimal("95"));
        assertTrue(service.save(3, form));
        assertEquals(new BigDecimal("95"), vehicle.getBatteryLevel());
    }
}
