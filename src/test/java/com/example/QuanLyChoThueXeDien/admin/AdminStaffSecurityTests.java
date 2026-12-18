package com.example.QuanLyChoThueXeDien.admin;

import com.example.QuanLyChoThueXeDien.admin.controllers.AdminStaffController;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminStaffRepository;
import com.example.QuanLyChoThueXeDien.admin.services.AdminStaffService;
import com.example.QuanLyChoThueXeDien.auth.services.CustomUserDetailsService;
import com.example.QuanLyChoThueXeDien.config.SecurityConfig;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import java.time.LocalDateTime;
import java.util.*;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(SpringExtension.class) @WebAppConfiguration
@ContextConfiguration(classes = AdminStaffSecurityTests.Config.class)
class AdminStaffSecurityTests {
    @Configuration @EnableWebSecurity @EnableWebMvc
    @Import({SecurityConfig.class, AdminStaffController.class})
    static class Config {
        @Bean CustomUserDetailsService users() { return mock(CustomUserDetailsService.class); }
        @Bean AdminStaffRepository staff() { return mock(AdminStaffRepository.class); }
        @Bean AdminStaffService service() { return mock(AdminStaffService.class); }
        @Bean org.thymeleaf.spring6.view.ThymeleafViewResolver views() {
            var resolver = new org.thymeleaf.templateresolver.ClassLoaderTemplateResolver();
            resolver.setPrefix("templates/"); resolver.setSuffix(".html"); resolver.setCharacterEncoding("UTF-8");
            var engine = new org.thymeleaf.spring6.SpringTemplateEngine(); engine.setTemplateResolver(resolver);
            var views = new org.thymeleaf.spring6.view.ThymeleafViewResolver();
            views.setTemplateEngine(engine); views.setCharacterEncoding("UTF-8"); return views;
        }
    }
    @Autowired WebApplicationContext context;
    @Autowired AdminStaffRepository staff;
    @Autowired AdminStaffService service;
    MockMvc mvc;
    final RequestPostProcessor admin=user("admin@example.com").roles("ADMIN");

    @BeforeEach void setup() {
        reset(staff,service);
        mvc=MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        when(staff.activeStations()).thenReturn(List.of(Map.of("MaTram",2,"TenTram","Trạm Quận 8")));
    }

    void existing(String status) {
        Map<String,Object> row=Map.of("MaNV",5,"MaTK",20,"MaTram",2,"HoTen","Trần An","SoDienThoai","0901234567","TrangThaiLamViec",status,
            "Email","nv@example.com","TrangThai",status,"NgayTao",LocalDateTime.of(2026,12,17,9,0),"TenTram","Trạm Quận 8");
        when(staff.findById(5)).thenReturn(Optional.of(row));
        when(staff.search("",2,"")).thenReturn(List.of(row));
        when(staff.countDocuments(5)).thenReturn(Map.of("SoBienBanGiao",3L,"SoBienBanTra",4L,"SoGPLX",1L));
    }

    @Test void staffAndCustomerAreForbidden() throws Exception {
        mvc.perform(get("/admin/staff").with(user("s@x").roles("STAFF"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/staff/5/resign").with(user("c@x").roles("CUSTOMER")).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void pagesRender() throws Exception {
        existing("ACTIVE");
        mvc.perform(get("/admin/staff").param("stationId","2").with(admin)).andExpect(status().isOk())
            .andExpect(content().string(containsString("/admin/staff/5/edit")))
            .andExpect(content().string(containsString("<option value=\"2\" selected=\"selected\">Trạm Quận 8</option>")));
        mvc.perform(get("/admin/staff/5").with(admin)).andExpect(status().isOk())
            .andExpect(content().string(containsString("/admin/staff/5/resign")));
        mvc.perform(get("/admin/staff/new").with(admin)).andExpect(status().isOk())
            .andExpect(content().string(containsString("name=\"confirmPassword\"")));
        mvc.perform(get("/admin/staff/5/edit").with(admin)).andExpect(status().isOk())
            .andExpect(content().string(containsString("nv@example.com")))
            .andExpect(content().string(not(containsString("name=\"password\""))));
    }

    @Test void resignedStaffCanBeReinstatedFromDetail() throws Exception {
        existing("INACTIVE");
        mvc.perform(get("/admin/staff/5").with(admin)).andExpect(content().string(containsString("/admin/staff/5/reinstate")));
        mvc.perform(get("/admin/staff/99").with(admin)).andExpect(redirectedUrl("/admin/staff"));
    }

    @Test void invalidFormKeepsInputButNotPassword() throws Exception {
        mvc.perform(post("/admin/staff").with(admin).with(csrf()).param("email","nv@example.com").param("password","bimat12345")
                .param("confirmPassword","bimat12345").param("fullName","Trần An").param("phone","123").param("stationId","2"))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString("Số điện thoại phải gồm 10 chữ số")))
            .andExpect(content().string(containsString("value=\"nv@example.com\"")))
            .andExpect(content().string(not(containsString("bimat12345"))));
        verifyNoInteractions(service);
    }

    @Test void createRedirectsOnSuccessAndShowsBusinessError() throws Exception {
        var request=post("/admin/staff").with(admin).with(csrf()).param("email","nv@example.com").param("password","bimat12345")
            .param("confirmPassword","bimat12345").param("fullName","Trần An").param("phone","0901234567").param("stationId","2");
        mvc.perform(request).andExpect(redirectedUrl("/admin/staff"));
        doThrow(new IllegalArgumentException("Email đã được đăng ký")).when(service).create(any(),eq("admin@example.com"));
        mvc.perform(request).andExpect(status().isOk()).andExpect(content().string(containsString("Email đã được đăng ký")));
    }

    @Test void updateDoesNotRequireEmailOrPassword() throws Exception {
        existing("ACTIVE");
        mvc.perform(post("/admin/staff/5").with(admin).with(csrf()).param("fullName","Trần Bình").param("phone","0901234567").param("stationId","2"))
            .andExpect(redirectedUrl("/admin/staff/5"));
        verify(service).update(eq(5),any(),eq("admin@example.com"));
    }
}
