package com.example.QuanLyChoThueXeDien.rental;

import com.example.QuanLyChoThueXeDien.rental.controllers.StaffPickupController;
import com.example.QuanLyChoThueXeDien.rental.services.StaffPickupService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class StaffPickupControllerTests {
    private final StaffPickupService service = mock(StaffPickupService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new StaffPickupController(service)).build();

    @Test void confirmBindsHandoverFieldsIntoExistingPost() throws Exception {
        mvc.perform(multipart("/staff/pickup").principal(() -> "staff")
                        .param("pickupAction", "confirm").param("rentalId", "123")
                        .param("batteryLevel", "90.5").param("interiorCondition", "Nội thất tốt")
                        .param("exteriorCondition", "Ngoại thất tốt").param("notes", "Ghi chú"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("successMessage"));
        verify(service).confirm(eq("staff"), eq(123), isNull(), argThat(form ->
                "90.5".equals(form.getBatteryLevel().toPlainString()) && "Nội thất tốt".equals(form.getInteriorCondition())
                        && "Ngoại thất tốt".equals(form.getExteriorCondition()) && "Ghi chú".equals(form.getNotes())));
    }

    @Test void malformedBatteryDoesNotReachConfirmService() throws Exception {
        mvc.perform(multipart("/staff/pickup").principal(() -> "staff")
                        .param("pickupAction", "confirm").param("rentalId", "123").param("batteryLevel", "invalid"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("errorMessage"));
        verifyNoInteractions(service);
    }

    @Test void noShowDoesNotRequireHandoverFields() throws Exception {
        mvc.perform(multipart("/staff/pickup").principal(() -> "staff")
                        .param("pickupAction", "no-show").param("rentalId", "123"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("successMessage"));
        verify(service).markNoShow("staff", 123);
        verifyNoMoreInteractions(service);
    }

    @Test void verifyAndRejectLicenseActionsReachService() throws Exception {
        mvc.perform(multipart("/staff/pickup").principal(() -> "staff").param("pickupAction", "verify-license")
                        .param("rentalId", "123").param("licenseNumber", "790123456789")
                        .param("issueDate", "2020-01-01").param("expiryDate", "2030-01-01"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("successMessage"));
        verify(service).verifyLicense(eq("staff"), eq(123), argThat(f -> "790123456789".equals(f.getLicenseNumber())
                && java.time.LocalDate.of(2030, 1, 1).equals(f.getExpiryDate())));
        mvc.perform(multipart("/staff/pickup").principal(() -> "staff").param("pickupAction", "reject-license")
                        .param("rentalId", "123").param("licenseRejectReason", "NO_LICENSE"))
                .andExpect(status().is3xxRedirection()).andExpect(flash().attributeExists("successMessage"));
        verify(service).rejectForLicense("staff", 123, "NO_LICENSE", "");
    }

    @Test void pickupPageShowsLicenseStateAndLocksHandover() throws Exception {
        var resolver = new org.thymeleaf.templateresolver.ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/"); resolver.setSuffix(".html"); resolver.setCharacterEncoding("UTF-8");
        var engine = new org.thymeleaf.spring6.SpringTemplateEngine(); engine.setTemplateResolver(resolver);
        var views = new org.thymeleaf.spring6.view.ThymeleafViewResolver();
        views.setTemplateEngine(engine); views.setCharacterEncoding("UTF-8");
        var page = MockMvcBuilders.standaloneSetup(new StaffPickupController(service)).setViewResolvers(views).build();

        var start = java.time.LocalDateTime.of(2030, 1, 2, 9, 0);
        var unverified = com.example.QuanLyChoThueXeDien.rental.dtos.PickupRentalDTO.builder().rentalId(5).customerName("Khách A")
                .vehicleModel("VF 8").licensePlate("51A-1").batteryLevel(java.math.BigDecimal.TEN).startAt(start).endAt(start.plusDays(1))
                .stationName("Trạm A").status("BOOKED").licenseError("GPLX của khách chưa được xác minh.")
                .licenseId(3).licenseNumber("790123456789").licenseStatus("Chưa xác minh").hasLicenseImage(true).build();
        when(service.search(eq("staff"), any(), any())).thenReturn(java.util.List.of(unverified));
        when(service.detail("staff", 5)).thenReturn(unverified);

        String html = page.perform(get("/staff/pickup").param("rentalId", "5").principal(() -> "staff"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        org.junit.jupiter.api.Assertions.assertAll(
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.contains("Cần kiểm tra tại trạm")),
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.contains("********6789")),
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.contains("value=\"verify-license\"")),
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.contains("data-pickup-action=\"reject-license\"")),
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.contains("Không mang GPLX")),
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.contains("/staff/licenses/3/image")),
                () -> org.junit.jupiter.api.Assertions.assertTrue(html.matches("(?s).*data-pickup-action=\"confirm\"[^>]*disabled=\"disabled\">\\s*Confirm Pickup.*")));
    }
}
