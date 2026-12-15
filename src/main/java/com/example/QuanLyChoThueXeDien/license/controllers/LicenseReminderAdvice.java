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
        if (license == null) return "Bạn cần khai giấy phép lái xe và được nhân viên xác minh trước khi xác nhận đơn thuê.";
        if (DrivingLicense.VERIFIED.equals(license.getVerificationStatus())) return null;
        return "GPLX của bạn đang ở trạng thái: " + license.getVerificationStatus()
                + ". Đơn thuê chỉ được xác nhận khi GPLX đã được xác minh.";
    }
}
