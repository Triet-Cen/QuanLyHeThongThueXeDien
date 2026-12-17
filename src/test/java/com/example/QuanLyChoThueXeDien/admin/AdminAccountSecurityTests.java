package com.example.QuanLyChoThueXeDien.admin;

import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelService;
import com.example.QuanLyChoThueXeDien.admin.controllers.AdminAccountController;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminAccountRepository;
import com.example.QuanLyChoThueXeDien.admin.services.AdminAccountService;
import com.example.QuanLyChoThueXeDien.auth.controllers.AuthController;
import com.example.QuanLyChoThueXeDien.auth.services.CustomUserDetailsService;
import com.example.QuanLyChoThueXeDien.auth.services.RegistrationService;
import com.example.QuanLyChoThueXeDien.config.SecurityConfig;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import com.example.QuanLyChoThueXeDien.search.services.VehicleSearchService;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.context.web.WebAppConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import java.util.List;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(SpringExtension.class) @WebAppConfiguration
@ContextConfiguration(classes = AdminAccountSecurityTests.Config.class)
class AdminAccountSecurityTests {
    @Configuration @EnableWebSecurity @EnableWebMvc
    @Import({SecurityConfig.class, AdminAccountController.class, AuthController.class})
    static class Config {
        @Bean CustomUserDetailsService users() { return mock(CustomUserDetailsService.class); }
        @Bean AdminAccountRepository accounts() { return mock(AdminAccountRepository.class); }
        @Bean AdminAccountService service() { return mock(AdminAccountService.class); }
        @Bean RegistrationService registration() { return mock(RegistrationService.class); }
        @Bean VehicleModelService models() { return mock(VehicleModelService.class); }
        @Bean RentalQuoteService quotes() { return mock(RentalQuoteService.class); }
        @Bean VehicleSearchService search() { return mock(VehicleSearchService.class); }
        @Bean org.thymeleaf.spring6.view.ThymeleafViewResolver views() {
            var resolver = new org.thymeleaf.templateresolver.ClassLoaderTemplateResolver();
            resolver.setPrefix("templates/"); resolver.setSuffix(".html"); resolver.setCharacterEncoding("UTF-8");
            var engine = new org.thymeleaf.spring6.SpringTemplateEngine(); engine.setTemplateResolver(resolver);
            var views = new org.thymeleaf.spring6.view.ThymeleafViewResolver();
            views.setTemplateEngine(engine); views.setCharacterEncoding("UTF-8"); return views;
        }
    }
    @Autowired WebApplicationContext context;
    @Autowired CustomUserDetailsService users;
    @Autowired AdminAccountRepository accounts;
    @Autowired PasswordEncoder encoder;
    MockMvc mvc;

    @BeforeEach void setup() { reset(users, accounts); mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build(); }

    @Test void customerAndStaffCannotOpenAccountAdmin() throws Exception {
        mvc.perform(get("/admin/accounts").with(user("c@x").roles("CUSTOMER"))).andExpect(status().isForbidden());
        mvc.perform(post("/admin/accounts/5/lock").with(user("s@x").roles("STAFF")).with(csrf())).andExpect(status().isForbidden());
        verifyNoInteractions(accounts);
    }

    @Test void adminSeesAccountList() throws Exception {
        when(accounts.search("","","")).thenReturn(List.of());
        mvc.perform(get("/admin/accounts").with(user("admin@example.com").roles("ADMIN")))
            .andExpect(status().isOk()).andExpect(content().string(containsString("Không tìm thấy tài khoản phù hợp.")));
    }

    java.util.Map<String,Object> row(int id,String email,String status,long openRentals) {
        var row=new java.util.HashMap<String,Object>(java.util.Map.of("MaTK",id,"Email",email,"VaiTro","CUSTOMER","TrangThai",status,
            "NgayTao",java.time.LocalDateTime.of(2026,12,5,9,30,15),"SoDonChuaXong",openRentals));
        for(String column : List.of("HoTen","SoDienThoai","TenTram")) row.put(column,null);
        return row;
    }

    @Test void listShowsLockButtonsShortDateAndOpenRentalWarning() throws Exception {
        when(accounts.search("","","")).thenReturn(List.of(row(1,"admin@example.com","ACTIVE",0),
            row(5,"hoang@gmail.com","ACTIVE",2),row(6,"lan@gmail.com","INACTIVE",0)));
        mvc.perform(get("/admin/accounts").with(user("admin@example.com").roles("ADMIN")))
            .andExpect(status().isOk())
            .andExpect(content().string(containsString(">05/12/26<")))
            .andExpect(content().string(containsString("Khách đang có 2 đơn chưa hoàn tất.")))
            .andExpect(content().string(containsString("/admin/accounts/5/lock")))
            .andExpect(content().string(containsString("/admin/accounts/6/unlock")))
            .andExpect(content().string(not(containsString("/admin/accounts/1/lock"))));
    }

    @Test void lockReturnsToList() throws Exception {
        mvc.perform(post("/admin/accounts/5/lock").with(user("admin@example.com").roles("ADMIN")).with(csrf()))
            .andExpect(redirectedUrl("/admin/accounts"));
    }

    MockHttpSession failLogin(String email,boolean disabled) throws Exception {
        when(users.loadUserByUsername(email)).thenReturn(User.withUsername(email).password(encoder.encode("dung-mat-khau"))
            .roles("CUSTOMER").disabled(disabled).build());
        return (MockHttpSession) mvc.perform(post("/login").param("email",email).param("password",disabled ? "dung-mat-khau" : "sai").with(csrf()))
            .andExpect(redirectedUrl("/login?error")).andReturn().getRequest().getSession(false);
    }

    @Test void lockedAccountGetsSpecificLoginMessage() throws Exception {
        MockHttpSession session=failLogin("locked@x",true);
        mvc.perform(get("/login").param("error","").session(session))
            .andExpect(content().string(containsString("Tài khoản đã bị khóa.")))
            .andExpect(content().string(not(containsString("Email hoặc mật khẩu không đúng."))));
    }

    @Test void wrongPasswordKeepsGenericMessage() throws Exception {
        MockHttpSession session=failLogin("active@x",false);
        mvc.perform(get("/login").param("error","").session(session))
            .andExpect(content().string(containsString("Email hoặc mật khẩu không đúng.")))
            .andExpect(content().string(not(containsString("Tài khoản đã bị khóa."))));
    }
}
