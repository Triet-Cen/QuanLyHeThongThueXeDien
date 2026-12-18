package com.example.QuanLyChoThueXeDien.vehicle;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelImageService;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelService;
import com.example.QuanLyChoThueXeDien.category.entities.VehicleCategory;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import com.example.QuanLyChoThueXeDien.search.services.VehicleSearchService;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.vehicle.controllers.CustomerVehicleModelController;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CustomerVehicleModelControllerTests {
    VehicleModelService models = mock(VehicleModelService.class);
    VehicleService vehicles = mock(VehicleService.class);
    VehicleSearchService search = mock(VehicleSearchService.class);
    RentalQuoteService quotes = mock(RentalQuoteService.class);
    VehicleModelImageService images = mock(VehicleModelImageService.class);
    MockMvc mvc;
    Station station = new Station();

    @BeforeEach
    void setup() {
        var category = new VehicleCategory();
        category.setCategoryName("SUV");
        category.setCategoryStatus("ACTIVE");
        var model = mock(VehicleModel.class);
        when(model.getModelId()).thenReturn(4);
        when(model.getModelName()).thenReturn("VF 5");
        when(model.getBrand()).thenReturn("VinFast");
        when(model.getSeatCount()).thenReturn(5);
        when(model.getModelStatus()).thenReturn("ACTIVE");
        when(model.getCategory()).thenReturn(category);
        when(models.findForEdit(4)).thenReturn(Optional.of(model));

        station.setStationId(2);
        station.setStationName("Trạm Quận 7");
        var vehicle = new Vehicle();
        vehicle.setLicensePlate("51K-920.03");
        vehicle.setVehicleStatus("Rented");
        vehicle.setBatteryLevel(new BigDecimal("76.00"));
        vehicle.setStation(station);
        when(vehicles.findByModelId(4)).thenReturn(List.of(vehicle));

        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        mvc = MockMvcBuilders.standaloneSetup(new CustomerVehicleModelController(models, vehicles, search, quotes, images))
                .setViewResolvers(views).build();
    }

    @Test
    void showsPriceStationsAndBookingFormIntoExistingFlow() throws Exception {
        when(quotes.displayDailyRates(any())).thenReturn(Map.of(4, new BigDecimal("850000")));
        when(search.bookingStations(4)).thenReturn(List.of(station));

        mvc.perform(get("/models/4"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("850.000đ")))
                .andExpect(content().string(containsString("Tiếp tục xem xe")))
                .andExpect(content().string(containsString("action=\"/vehicles\"")))
                .andExpect(content().string(containsString("name=\"bookModelId\" value=\"4\"")))
                .andExpect(content().string(containsString("name=\"checkAvailability\" value=\"true\"")))
                .andExpect(content().string(containsString("<option value=\"2\">Trạm Quận 7 (0 xe sẵn sàng)</option>")))
                .andExpect(content().string(containsString("data-category-id=\"RENTED\"")))
                .andExpect(content().string(containsString("badge-blue\">Đang cho thuê")))
                .andExpect(content().string(containsString("width:76%")))
                .andExpect(content().string(not(containsString("disabled"))));
    }

    @Test
    void countsOnlyReadyVehiclesPerStation() throws Exception {
        var other = new Station();
        other.setStationId(3);
        other.setStationName("Trạm Thủ Đức");
        when(vehicles.findByModelId(4)).thenReturn(List.of(
                vehicle(station, "Available"), vehicle(station, "AVAILABLE"), vehicle(station, "Booked"),
                vehicle(other, "Maintenance"), vehicle(other, "Rented")));
        when(quotes.displayDailyRates(any())).thenReturn(Map.of(4, new BigDecimal("850000")));
        when(search.bookingStations(4)).thenReturn(List.of(station, other));

        mvc.perform(get("/models/4").principal(() -> "kh@test.vn"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Còn 2 xe sẵn sàng")))
                .andExpect(content().string(containsString("Trạm Quận 7 (2 xe sẵn sàng)</option>")))
                .andExpect(content().string(containsString("Hiện chưa có xe sẵn sàng")))
                .andExpect(content().string(containsString("Trạm Thủ Đức (0 xe sẵn sàng)</option>")));
    }

    private static Vehicle vehicle(Station station, String status) {
        var vehicle = new Vehicle();
        vehicle.setLicensePlate("51K-000.01");
        vehicle.setVehicleStatus(status);
        vehicle.setBatteryLevel(new BigDecimal("80"));
        vehicle.setStation(station);
        return vehicle;
    }

    @Test
    void withoutPriceOrStationsBookingIsUnavailable() throws Exception {
        when(quotes.displayDailyRates(any())).thenReturn(Map.of());
        when(search.bookingStations(4)).thenReturn(List.of());

        mvc.perform(get("/models/4").principal(() -> "kh@test.vn"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chưa có giá thuê")))
                .andExpect(content().string(containsString("chưa mở đặt tại trạm nào")))
                .andExpect(content().string(not(containsString("name=\"bookModelId\""))));
    }

    @Test
    void withoutPriceButWithStationsSubmitIsDisabled() throws Exception {
        when(quotes.displayDailyRates(any())).thenReturn(Map.of());
        when(search.bookingStations(4)).thenReturn(List.of(station));

        mvc.perform(get("/models/4").principal(() -> "kh@test.vn"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("disabled=\"disabled\"")));
    }
}
