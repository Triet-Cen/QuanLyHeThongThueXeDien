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
}
