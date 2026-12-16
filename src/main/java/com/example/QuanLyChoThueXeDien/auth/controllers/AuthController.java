package com.example.QuanLyChoThueXeDien.auth.controllers;


import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelService;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import com.example.QuanLyChoThueXeDien.auth.dtos.RegisterRequest;
import com.example.QuanLyChoThueXeDien.auth.services.RegistrationService;
import com.example.QuanLyChoThueXeDien.search.dtos.VehicleSearchForm;
import com.example.QuanLyChoThueXeDien.search.services.VehicleKeywordMatcher;
import com.example.QuanLyChoThueXeDien.search.services.VehicleSearchService;
import com.example.QuanLyChoThueXeDien.session.BookingSession;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.security.core.Authentication;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.web.WebAttributes;

import java.security.Principal;

@Controller
public class AuthController {

    private final RegistrationService registrationService;
    private final VehicleModelService vehicleModelService;
    private final RentalQuoteService rentalQuoteService;
    private final VehicleSearchService searchService;

    public AuthController(RegistrationService registrationService,
                          VehicleModelService vehicleModelService,
                          RentalQuoteService rentalQuoteService,
                          VehicleSearchService searchService) {
        this.registrationService = registrationService;
        this.vehicleModelService = vehicleModelService;
        this.rentalQuoteService = rentalQuoteService;
        this.searchService = searchService;
    }

    @GetMapping("/")
    public String index(){
        return "redirect:/home";
    }

    @GetMapping("/login")
    public String login(jakarta.servlet.http.HttpServletRequest request, Model model){
        // failureUrl("/login?error") đã lưu lỗi vào session; đọc xong xóa để F5 không hiện lại.
        jakarta.servlet.http.HttpSession session = request.getSession(false);
        if (session != null) {
            Object error = session.getAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
            session.removeAttribute(WebAttributes.AUTHENTICATION_EXCEPTION);
            model.addAttribute("accountLocked", error instanceof DisabledException);
        }
        return "user/auth/login";
    }

    @GetMapping("/register")
    public String registerPage(Model model){
            model.addAttribute("registerRequest", new RegisterRequest());
            return "user/auth/register";
    }

    @GetMapping("/after-login")
    public String redirectAfterLogin(Authentication authentication, jakarta.servlet.http.HttpSession session){
        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority())
                );
        if(isAdmin==true){
            return "redirect:/admin";
        }

        boolean isStaff = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_STAFF".equals(authority.getAuthority()));

        if (isStaff) {
            return "redirect:/staff/pickup";
        }

        if (authentication.getAuthorities().stream().anyMatch(a -> "ROLE_CUSTOMER".equals(a.getAuthority()))
                && BookingSession.getSelection(session) != null) {
            return "redirect:/bookings/confirm";
        }
        return "redirect:/home";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registerRequest") RegisterRequest request,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes
    ) {
        if (bindingResult.hasErrors()) {
            return "user/auth/register";
        }

        try {
            registrationService.register(request);
        } catch (IllegalArgumentException exception) {
            model.addAttribute("error", exception.getMessage());
            return "user/auth/register";
        } catch (DataIntegrityViolationException exception) {

            model.addAttribute(
                    "error",
                    "Dữ liệu đăng ký bị trùng hoặc không hợp lệ"
            );
            return "user/auth/register";
        }

        redirectAttributes.addFlashAttribute(
                "success",
                "Đăng ký thành công"
        );

        return "redirect:/login";
    }

    @GetMapping("/home")
    public String home(Model model, Principal principal, @RequestParam(required = false) String q) {
        List<VehicleModel> vehicleModels = vehicleModelService.findAll().stream()
                .filter(item -> "ACTIVE".equals(item.getModelStatus()))
                .filter(item -> "ACTIVE".equals(item.getCategory().getCategoryStatus()))
                .filter(item -> VehicleKeywordMatcher.matches(item, q))
                .toList();

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        Map<Integer, BigDecimal> dailyRates = rentalQuoteService.displayDailyRates(today);

        vehicleModels= vehicleModels.stream()
                        .filter(item->dailyRates.get(item.getModelId())!=null)
                                .toList();

        model.addAttribute(
                "email",
                principal == null ? null : principal.getName()
        );
        model.addAttribute("vehicleModels", vehicleModels);
        model.addAttribute("dailyRates", dailyRates);

        var options = searchService.options();

        model.addAttribute("searchForm", new VehicleSearchForm());
        model.addAttribute("stations", options.stations());
        model.addAttribute("categories", options.categories());
        model.addAttribute("searchModels", options.models());
        model.addAttribute("searchAttempted", false);
        model.addAttribute("searchSucceeded", false);

        return "home";
    }

}
