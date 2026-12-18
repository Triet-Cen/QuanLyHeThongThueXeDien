package com.example.QuanLyChoThueXeDien.config;

import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelImageStorage;
import com.example.QuanLyChoThueXeDien.auth.entities.AccountStatus;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Đá phiên đang đăng nhập của tài khoản vừa bị khóa, không cần sửa SecurityConfig. */
@Configuration
@RequiredArgsConstructor
public class AccountStatusInterceptor implements HandlerInterceptor, WebMvcConfigurer {
    private final AccountRepository accounts;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).excludePathPatterns(
            "/login","/logout","/error","/css/**","/js/**","/images/**","/video/**","/payments/vnpay/ipn");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler(VehicleModelImageStorage.URL_PREFIX + "**")
            .addResourceLocations(new FileSystemResource(VehicleModelImageStorage.ROOT + "/"));
    }

    @Override
    public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) throws IOException {
        Authentication auth=SecurityContextHolder.getContext().getAuthentication();
        if(auth==null || auth instanceof AnonymousAuthenticationToken || !auth.isAuthenticated()) return true;
        if(accounts.findStatusByEmail(auth.getName()).filter(AccountStatus.ACTIVE::equalsIgnoreCase).isPresent()) return true;
        HttpSession session=request.getSession(false);
        if(session!=null) session.invalidate();
        SecurityContextHolder.clearContext();
        response.sendRedirect(request.getContextPath()+"/login?locked");
        return false;
    }
}
