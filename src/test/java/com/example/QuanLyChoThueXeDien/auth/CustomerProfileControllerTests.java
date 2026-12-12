package com.example.QuanLyChoThueXeDien.auth;

import com.example.QuanLyChoThueXeDien.auth.controllers.CustomerProfileController;
import com.example.QuanLyChoThueXeDien.auth.dtos.ProfileForm;
import com.example.QuanLyChoThueXeDien.auth.services.CustomerProfileService;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.services.DrivingLicenseService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.spring6.view.ThymeleafViewResolver;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CustomerProfileControllerTests {
    CustomerProfileService profiles = mock(CustomerProfileService.class);
    DrivingLicenseService licenses = mock(DrivingLicenseService.class);
    MockMvc mvc;

    @BeforeEach
    void setup() {
        var form = new ProfileForm();
        form.setFullName("Minh Anh");
        form.setPhone("0901234567");
        when(profiles.getForm("kh@test.vn")).thenReturn(form);

        var resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setCharacterEncoding("UTF-8");
        var engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        var views = new ThymeleafViewResolver();
        views.setTemplateEngine(engine);
        views.setCharacterEncoding("UTF-8");
        mvc = MockMvcBuilders.standaloneSetup(new CustomerProfileController(profiles, licenses))
                .setViewResolvers(views).build();
    }

    @Test
    void withoutLicenseShowsGrayBadgeAndReminder() throws Exception {
        mvc.perform(get("/profile").principal(() -> "kh@test.vn"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("badge-gray\">Chưa tải lên")))
                .andExpect(content().string(containsString("Bạn cần GPLX đã xác minh để đặt xe")))
                .andExpect(content().string(containsString("value=\"kh@test.vn\" readonly")))
                .andExpect(content().string(containsString("<span class=\"avatar\" aria-hidden=\"true\">M</span>")));
    }

    @Test
    void badgeAndReminderFollowLicenseStatus() throws Exception {
        var license = new DrivingLicense();
        when(licenses.own("kh@test.vn")).thenReturn(license);
        var expected = Map.of(
                DrivingLicense.VERIFIED, "badge-green\">Đã xác minh",
                DrivingLicense.UNVERIFIED, "badge-amber\">Chờ duyệt",
                DrivingLicense.REJECTED, "badge-red\">Bị từ chối");
        for (var entry : expected.entrySet()) {
            license.setVerificationStatus(entry.getKey());
            var reminder = containsString("Bạn cần GPLX đã xác minh để đặt xe");
            mvc.perform(get("/profile").principal(() -> "kh@test.vn"))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(entry.getValue())))
                    .andExpect(content().string(DrivingLicense.VERIFIED.equals(entry.getKey()) ? not(reminder) : reminder));
        }
    }

    @Test
    void invalidSubmissionShowsFieldErrorsAndKeepsLicenseBadge() throws Exception {
        mvc.perform(post("/profile").principal(() -> "kh@test.vn")
                        .param("fullName", "").param("phone", "123"))
                .andExpect(status().isOk())
                .andExpect(view().name("user/profile"))
                .andExpect(content().string(containsString("Vui lòng nhập họ và tên")))
                .andExpect(content().string(containsString("Số điện thoại phải gồm 10 chữ số")))
                .andExpect(content().string(containsString("is-invalid")))
                .andExpect(content().string(containsString("data-start-dirty=\"true\"")))
                .andExpect(content().string(containsString("badge-gray\">Chưa tải lên")));
        verify(profiles, never()).update(any(), any());
        verify(licenses).own("kh@test.vn");
    }

    @Test
    void validSubmissionSavesAndRedirects() throws Exception {
        mvc.perform(post("/profile").principal(() -> "kh@test.vn")
                        .param("fullName", "Minh Anh").param("phone", "0901234567"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/profile"))
                .andExpect(flash().attribute("successMessage", "Đã lưu thông tin hồ sơ"));
        verify(profiles).update(eq("kh@test.vn"), any());
    }
}
