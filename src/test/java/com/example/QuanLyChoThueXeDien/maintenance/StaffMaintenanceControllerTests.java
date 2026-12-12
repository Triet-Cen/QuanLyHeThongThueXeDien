package com.example.QuanLyChoThueXeDien.maintenance;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.auth.entities.CustomerProfile;
import com.example.QuanLyChoThueXeDien.maintenance.controllers.StaffMaintenanceController;
import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceDetail;
import com.example.QuanLyChoThueXeDien.maintenance.entities.VehicleMaintenance;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceService;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.station.entities.Station;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StaffMaintenanceControllerTests {
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 9, 10, 0);
    private final MaintenanceService service = mock(MaintenanceService.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new StaffMaintenanceController(service))
            .setViewResolvers(views())
            .build();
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
        Station station = new Station();
        station.setStationId(1);
        station.setStationName("Trạm Q1");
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
        ticket.setReason("Pin dưới 80% khi trả xe đơn #5");
        ticket.setStartedAt(now.minusHours(1));
        ticket.setStatus(VehicleMaintenance.PENDING);
        ticket.setIncidentId(12);
    }

    @Test
    void pageShowsOpenTicketWithBookedWarningAndActions() throws Exception {
        CustomerProfile customer = new CustomerProfile();
        customer.setFullName("Nguyễn An");
        Rental booked = new Rental();
        booked.setRentalId(88);
        booked.setCustomer(customer);
        booked.setStartAt(now.plusDays(2));
        booked.setEndAt(now.plusDays(3));

        when(service.list(eq("staff"), any())).thenReturn(List.of(ticket));
        when(service.detail("staff", 7)).thenReturn(new MaintenanceDetail(ticket, List.of(booked)));
        when(service.openableVehicles("staff")).thenReturn(List.of());

        mvc.perform(get("/staff/maintenance").param("maintenanceId", "7").principal(() -> "staff"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("51A-12345")))
                .andExpect(content().string(containsString("Chờ xử lý")))
                .andExpect(content().string(containsString("#12")))
                .andExpect(content().string(containsString("Xe có 1 đơn đã đặt.")))
                .andExpect(content().string(containsString("Đơn #88 · Nguyễn An")))
                .andExpect(content().string(containsString("Bắt đầu xử lý")))
                .andExpect(content().string(containsString("min=\"80\"")))
                .andExpect(content().string(containsString("/staff/maintenance/7/complete")));

        verify(service).list(eq("staff"), argThat(f -> "OPEN".equals(f.status())));
    }

    @Test
    void completedTicketHasNoActions() throws Exception {
        ticket.setStatus(VehicleMaintenance.COMPLETED);
        ticket.setCompletedAt(now);
        ticket.setBatteryAfter(new BigDecimal("90"));
        when(service.list(eq("staff"), any())).thenReturn(List.of());
        when(service.detail("staff", 7)).thenReturn(new MaintenanceDetail(ticket, List.of()));

        mvc.perform(get("/staff/maintenance").param("maintenanceId", "7").principal(() -> "staff"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Đã hoàn tất")))
                .andExpect(content().string(containsString("90%")))
                .andExpect(content().string(not(containsString("id=\"complete-form\""))))
                .andExpect(content().string(not(containsString("Bắt đầu xử lý"))));
    }

    @Test
    void allStatusMeansNoStatusFilter() throws Exception {
        mvc.perform(get("/staff/maintenance").param("status", "ALL").principal(() -> "staff"))
                .andExpect(status().isOk());
        verify(service).list(eq("staff"), argThat(f -> f.status() == null));
    }

    @Test
    void completeParsesBattery() throws Exception {
        mvc.perform(post("/staff/maintenance/7/complete").param("batteryAfter", "85.5").principal(() -> "staff"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));
        verify(service).complete("staff", 7, new BigDecimal("85.5"));
    }

    @Test
    void malformedBatteryDoesNotReachService() throws Exception {
        mvc.perform(post("/staff/maintenance/7/complete").param("batteryAfter", "abc").principal(() -> "staff"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        verify(service, never()).complete(any(), any(), any());
    }

    @Test
    void serviceRejectionIsShownAsError() throws Exception {
        doThrow(new IllegalArgumentException("Phiếu bảo trì đã được hoàn tất. Vui lòng tải lại trang."))
                .when(service).complete("staff", 7, new BigDecimal("90"));
        mvc.perform(post("/staff/maintenance/7/complete").param("batteryAfter", "90").principal(() -> "staff"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("errorMessage", "Phiếu bảo trì đã được hoàn tất. Vui lòng tải lại trang."));
    }

    @Test
    void openWithoutVehicleKeepsReason() throws Exception {
        mvc.perform(post("/staff/maintenance/open").param("reason", "Sạc pin").principal(() -> "staff"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"))
                .andExpect(flash().attribute("openReason", "Sạc pin"));
        verify(service, never()).open(any(), any(), any());
    }

    @Test
    void openRedirectsToNewTicket() throws Exception {
        when(service.open("staff", 3, "Sạc pin")).thenReturn(9);
        mvc.perform(post("/staff/maintenance/open").param("vehicleId", "3").param("reason", "Sạc pin")
                        .principal(() -> "staff"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/staff/maintenance?maintenanceId=9"));
    }
}
