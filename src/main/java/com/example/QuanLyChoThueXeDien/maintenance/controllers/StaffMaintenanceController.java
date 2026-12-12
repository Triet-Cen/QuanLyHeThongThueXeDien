package com.example.QuanLyChoThueXeDien.maintenance.controllers;

import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceFilter;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/staff/maintenance")
@RequiredArgsConstructor
public class StaffMaintenanceController {

    private final MaintenanceService maintenanceService;

    // Danh sách phiếu của trạm (mặc định phiếu đang mở); có maintenanceId thì hiện thêm chi tiết.
    @GetMapping
    public String list(@RequestParam(name = "status", defaultValue = MaintenanceFilter.OPEN) String status,
                       @RequestParam(name = "query", defaultValue = "") String query,
                       @RequestParam(name = "maintenanceId", required = false) Integer maintenanceId,
                       Principal principal,
                       Model model) {
        String email = principal.getName();
        model.addAttribute("status", status);
        model.addAttribute("query", query.strip());
        model.addAttribute("selected", null);

        try {
            model.addAttribute("maintenances", maintenanceService.list(email,
                    new MaintenanceFilter("ALL".equals(status) ? null : status, null, null, null, query)));
        } catch (IllegalArgumentException exception) {
            model.addAttribute("maintenances", List.of());
            model.addAttribute("errorMessage", exception.getMessage());
        }
        model.addAttribute("openableVehicles", maintenanceService.openableVehicles(email));

        if (maintenanceId != null) {
            try {
                model.addAttribute("selected", maintenanceService.detail(email, maintenanceId));
            } catch (IllegalArgumentException exception) {
                model.addAttribute("errorMessage", exception.getMessage());
            }
        }
        return "staff/maintenance";
    }

    @PostMapping("/open")
    public String open(@RequestParam(name = "vehicleId", required = false) Integer vehicleId,
                       @RequestParam(name = "reason", defaultValue = "") String reason,
                       Principal principal,
                       RedirectAttributes redirect) {
        try {
            if (vehicleId == null) {
                throw new IllegalArgumentException("Vui lòng chọn xe cần bảo trì.");
            }
            Integer id = maintenanceService.open(principal.getName(), vehicleId, reason);
            redirect.addFlashAttribute("successMessage", "Đã mở phiếu bảo trì #" + id + ". Xe chuyển sang Bảo trì.");
            redirect.addAttribute("maintenanceId", id);
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
            redirect.addFlashAttribute("openReason", reason);
            redirect.addFlashAttribute("openVehicleId", vehicleId);
        } catch (ConcurrencyFailureException | DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Xe đang được xử lý hoặc dữ liệu đã thay đổi. Vui lòng tải lại.");
        }
        return "redirect:/staff/maintenance";
    }

    @PostMapping("/{id}/start")
    public String start(@PathVariable Integer id,
                        Principal principal,
                        RedirectAttributes redirect) {
        try {
            maintenanceService.start(principal.getName(), id);
            redirect.addFlashAttribute("successMessage", "Phiếu #" + id + " đã chuyển sang Đang thực hiện.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        } catch (ConcurrencyFailureException | DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Phiếu đang được xử lý. Vui lòng tải lại.");
        }
        redirect.addAttribute("maintenanceId", id);
        return "redirect:/staff/maintenance";
    }

    @PostMapping("/{id}/complete")
    public String complete(@PathVariable Integer id,
                           @RequestParam(name = "batteryAfter", defaultValue = "") String batteryAfter,
                           Principal principal,
                           RedirectAttributes redirect) {
        try {
            maintenanceService.complete(principal.getName(), id, MaintenanceService.parseBattery(batteryAfter));
            redirect.addFlashAttribute("successMessage", "Đã hoàn tất phiếu bảo trì #" + id + ".");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        } catch (ConcurrencyFailureException | DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Phiếu đang được xử lý. Vui lòng tải lại.");
        }
        redirect.addAttribute("maintenanceId", id);
        return "redirect:/staff/maintenance";
    }
}
