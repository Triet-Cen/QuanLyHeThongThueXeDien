package com.example.QuanLyChoThueXeDien.maintenance;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.auth.entities.CustomerProfile;
import com.example.QuanLyChoThueXeDien.maintenance.controllers.AdminMaintenanceController;
import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceDetail;
import com.example.QuanLyChoThueXeDien.maintenance.entities.VehicleMaintenance;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceService;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.station.services.StationService;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class AdminMaintenanceControllerTests {
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 9, 10, 0);
    private final MaintenanceService service = mock(MaintenanceService.class);
    private final StationService stations = mock(StationService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new AdminMaintenanceController(service, stations))
            .setViewResolvers(views())
            .build();
    private final Station station = new Station();
    private final Vehicle vehicle = new Vehicle();
    private final VehicleMaintenance ticket = new VehicleMaintenance();

    private static ThymeleafViewResolver views() {
        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        return views;
    }

    @BeforeEach
    void setUp() {
        station.setStationId(2);
        station.setStationName("Trạm Q7");
        VehicleModel model = mock(VehicleModel.class);
        when(model.getModelName()).thenReturn("VF 8");
        vehicle.setVehicleId(3);
        vehicle.setLicensePlate("51A-12345");
        vehicle.setVehicleModel(model);
        vehicle.setStation(station);
        vehicle.setVehicleStatus("Maintenance");
        vehicle.setBatteryLevel(new BigDecimal("40"));

        ticket.setMaintenanceId(7);
        ticket.setVehicle(vehicle);
        ticket.setReason("Bảo dưỡng định kỳ");
        ticket.setStartedAt(now.minusHours(1));
        ticket.setStatus(VehicleMaintenance.IN_PROGRESS);
        when(stations.findAll()).thenReturn(List.of(station));
    }

    @Test
    void listPassesAllFiltersToService() throws Exception {
        when(service.list(eq("admin"), any())).thenReturn(List.of(ticket));

        mvc.perform(get("/admin/maintenance").principal(() -> "admin")
                        .param("status", "COMPLETED").param("station", "2")
                        .param("from", "2026-12-01").param("to", "2026-12-09").param("q", "51A"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("BT7")))
                .andExpect(content().string(containsString("Trạm Q7")))
                .andExpect(content().string(containsString("Đang thực hiện")));

        verify(service).list(eq("admin"), argThat(f -> "COMPLETED".equals(f.status())
                && f.stationId() == 2
                && LocalDate.of(2026, 12, 1).equals(f.fromDate())
                && LocalDate.of(2026, 12, 9).equals(f.toDate())
                && "51A".equals(f.keyword())));
    }

    @Test
    void defaultListShowsAllStatuses() throws Exception {
        mvc.perform(get("/admin/maintenance").principal(() -> "admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Không có phiếu bảo trì phù hợp.")));
        verify(service).list(eq("admin"), argThat(f -> f.status() == null && f.stationId() == null));
    }

    @Test
    void detailShowsBookedRentalsWithLinkToAdminRental() throws Exception {
        CustomerProfile customer = new CustomerProfile();
        customer.setFullName("Nguyễn An");
        Rental booked = new Rental();
        booked.setRentalId(88);
        booked.setCustomer(customer);
        booked.setStartAt(now.plusDays(2));
        booked.setEndAt(now.plusDays(3));
        when(service.detail("admin", 7)).thenReturn(new MaintenanceDetail(ticket, List.of(booked)));

        mvc.perform(get("/admin/maintenance/7").principal(() -> "admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Xe có 1 đơn đã đặt.")))
                .andExpect(content().string(containsString("href=\"/admin/rentals/88\"")))
                .andExpect(content().string(containsString("/admin/maintenance/7/complete")))
                .andExpect(content().string(not(containsString("Bắt đầu xử lý"))));
    }

    @Test
    void completedDetailHasNoActions() throws Exception {
        ticket.setStatus(VehicleMaintenance.COMPLETED);
        ticket.setCompletedAt(now);
        ticket.setBatteryAfter(new BigDecimal("95"));
        when(service.detail("admin", 7)).thenReturn(new MaintenanceDetail(ticket, List.of()));

        mvc.perform(get("/admin/maintenance/7").principal(() -> "admin"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quản trị viên")))
                .andExpect(content().string(not(containsString("id=\"complete-form\""))));
    }

    @Test
    void completeUsesSharedServiceAndReturnsToDetail() throws Exception {
        mvc.perform(post("/admin/maintenance/7/complete").param("batteryAfter", "90").principal(() -> "admin"))
                .andExpect(redirectedUrl("/admin/maintenance/7"))
                .andExpect(flash().attributeExists("successMessage"));
        verify(service).complete("admin", 7, new BigDecimal("90"));
    }

    @Test
    void openRedirectsToNewTicketDetail() throws Exception {
        when(service.open("admin", 3, "Sạc pin")).thenReturn(9);
        mvc.perform(post("/admin/maintenance/open").param("vehicleId", "3").param("reason", "Sạc pin")
                        .principal(() -> "admin"))
                .andExpect(redirectedUrl("/admin/maintenance/9"));
    }

    @Test
    void openRejectionReturnsToListKeepingInput() throws Exception {
        when(service.open("admin", 3, "Sạc pin")).thenThrow(new IllegalArgumentException("Xe đang cho thuê, không thể mở phiếu bảo trì."));
        mvc.perform(post("/admin/maintenance/open").param("vehicleId", "3").param("reason", "Sạc pin")
                        .principal(() -> "admin"))
                .andExpect(redirectedUrl("/admin/maintenance"))
                .andExpect(flash().attribute("errorMessage", "Xe đang cho thuê, không thể mở phiếu bảo trì."))
                .andExpect(flash().attribute("openReason", "Sạc pin"));
    }
}
