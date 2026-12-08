package com.example.QuanLyChoThueXeDien.returning;

import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.returning.controllers.StaffReturnController;
import com.example.QuanLyChoThueXeDien.returning.dtos.ReturnRentalDTO;
import com.example.QuanLyChoThueXeDien.returning.services.StaffReturnService;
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
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StaffReturnControllerTests {
    private final LocalDateTime now = LocalDateTime.of(2026, 12, 7, 13, 5);
    private final StaffReturnService service = mock(StaffReturnService.class);
    private final RentalClock clock = mock(RentalClock.class);
    private final MockMvc mvc = MockMvcBuilders
            .standaloneSetup(new StaffReturnController(service, clock))
            .setViewResolvers(views())
            .build();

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

    private ReturnRentalDTO.ReturnRentalDTOBuilder rental() {
        return ReturnRentalDTO.builder()
                .rentalId(123).customerName("Nguyễn An").phone("0900000000")
                .vehicleModel("VF 8").licensePlate("51A-12345").stationName("Trạm Q1")
                .startAt(now.minusDays(1)).endAt(now.minusHours(3))
                .dailyRate(new BigDecimal("1200000")).rentalAmount(new BigDecimal("1200000"))
                .status("RENTED").lateHours(4).lateFee(new BigDecimal("200000"));
    }

    @Test
    void pageRendersReceiveFormWithReturnTimeAndNoPhotoDialog() throws Exception {
        when(clock.now()).thenReturn(now);
        when(service.search("staff", "")).thenReturn(List.of(rental().overdue(true).build()));
        when(service.detail("staff", 123)).thenReturn(rental().build());

        mvc.perform(get("/staff/returns").param("rentalId", "123").principal(() -> "staff"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Quá giờ trả")))
                .andExpect(content().string(containsString("value=\"2026-12-07T13:05\"")))
                .andExpect(content().string(containsString("200.000đ")))
                .andExpect(content().string(containsString("no-photo-dialog")))
                .andExpect(content().string(containsString("Vẫn xác nhận")));
    }

    @Test
    void receivedRentalShowsReadOnlyReportWithoutForm() throws Exception {
        when(clock.now()).thenReturn(now);
        when(service.search("staff", "")).thenReturn(List.of());
        when(service.detail("staff", 123)).thenReturn(rental().received(true)
                .returnedAt(now.minusHours(2)).returnBattery(new BigDecimal("85"))
                .vehicleCondition("NORMAL").build());

        mvc.perform(get("/staff/returns").param("rentalId", "123").principal(() -> "staff"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chờ xử lý phát sinh")))
                .andExpect(content().string(containsString("Không có ảnh (đã xác nhận)")))
                .andExpect(content().string(not(containsString("id=\"return-form\""))));
    }

    @Test
    void receiveBindsEnteredReturnTime() throws Exception {
        when(service.receive(eq("staff"), eq(123), any(), any())).thenReturn(true);

        mvc.perform(multipart("/staff/returns/123/receive").principal(() -> "staff")
                        .param("returnedAt", "2026-12-07T10:30").param("batteryLevel", "85")
                        .param("vehicleCondition", "NORMAL").param("confirmNoPhoto", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("successMessage"));

        verify(service).receive(eq("staff"), eq(123), argThat(form ->
                LocalDateTime.of(2026, 12, 7, 10, 30).equals(form.getReturnedAt())
                        && form.isConfirmNoPhoto()), any());
    }

    @Test
    void malformedReturnTimeDoesNotReachService() throws Exception {
        mvc.perform(multipart("/staff/returns/123/receive").principal(() -> "staff")
                        .param("returnedAt", "khong-phai-ngay").param("batteryLevel", "85"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("errorMessage"));
        verify(service, never()).receive(any(), any(), any(), any());
    }
}
