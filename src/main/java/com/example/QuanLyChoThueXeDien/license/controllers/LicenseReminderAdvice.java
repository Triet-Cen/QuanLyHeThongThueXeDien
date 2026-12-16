package com.example.QuanLyChoThueXeDien.license.controllers;

import com.example.QuanLyChoThueXeDien.auth.controllers.AuthController;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.services.DrivingLicenseService;
import com.example.QuanLyChoThueXeDien.search.controllers.VehicleSearchController;
import com.example.QuanLyChoThueXeDien.vehicle.controllers.CustomerVehicleModelController;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(assignableTypes = {AuthController.class, VehicleSearchController.class, CustomerVehicleModelController.class})
public class LicenseReminderAdvice {
    private final DrivingLicenseService licenses;

    public LicenseReminderAdvice(DrivingLicenseService licenses) {
        this.licenses = licenses;
    }

    @ModelAttribute("licenseReminder")
    public String licenseReminder(Authentication authentication) {
        if (authentication == null || authentication.getAuthorities().stream()
                .noneMatch(authority -> "ROLE_CUSTOMER".equals(authority.getAuthority()))) return null;
        DrivingLicense license = licenses.own(authentication.getName());
        if (license == null) return "Bạn có thể khai GPLX trước để nhận xe nhanh hơn, hoặc mang GPLX hạng B bản gốc đến trạm để nhân viên xác minh.";
        if (DrivingLicense.VERIFIED.equals(license.getVerificationStatus())) return null;
        return "GPLX của bạn đang ở trạng thái: " + license.getVerificationStatus()
                + ". Khi nhận xe, vui lòng mang GPLX bản gốc để nhân viên xác minh tại trạm.";
    }
}
