package com.example.QuanLyChoThueXeDien.search;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.repositories.VehicleModelRepository;
import com.example.QuanLyChoThueXeDien.category.entities.VehicleCategory;
import com.example.QuanLyChoThueXeDien.category.repositories.VehicleCategoryRepository;
import com.example.QuanLyChoThueXeDien.pricing.repositories.RentalPriceRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.search.dtos.VehicleSearchCard;
import com.example.QuanLyChoThueXeDien.search.dtos.VehicleSearchForm;
import com.example.QuanLyChoThueXeDien.search.services.VehicleSearchService;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.station.repositories.StationRepository;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class VehicleSearchServiceTests {
    @Test
    void eachCardCarriesHowManyVehiclesOfItsModelAreLeft() {
        var stations = mock(StationRepository.class);
        var vehicles = mock(VehicleRepository.class);
        var clock = mock(RentalClock.class);
        var station = new Station();
        station.setStationStatus("ACTIVE");
        when(stations.findById(2)).thenReturn(Optional.of(station));
        when(clock.now()).thenReturn(LocalDateTime.of(2030, 1, 1, 8, 0));
        var found = List.of(vehicle(4, station), vehicle(4, station), vehicle(5, station));
        when(vehicles.searchAvailable(any(), any(), any(), any(), any(), any())).thenReturn(found);
        var service = new VehicleSearchService(stations, mock(VehicleCategoryRepository.class),
                mock(VehicleModelRepository.class), vehicles, mock(RentalPriceRepository.class), clock);
        var form = new VehicleSearchForm();
        form.setStationId(2);
        form.setStartAt(LocalDateTime.of(2030, 1, 2, 8, 0));
        form.setEndAt(LocalDateTime.of(2030, 1, 3, 8, 0));

        assertEquals(List.of(2L, 2L, 1L),
                service.search(form).stream().map(VehicleSearchCard::modelVehiclesLeft).toList());
    }

    private static Vehicle vehicle(int modelId, Station station) {
        var model = mock(VehicleModel.class);
        when(model.getModelId()).thenReturn(modelId);
        when(model.getCategory()).thenReturn(new VehicleCategory());
        var vehicle = new Vehicle();
        vehicle.setVehicleModel(model);
        vehicle.setStation(station);
        return vehicle;
    }
}
