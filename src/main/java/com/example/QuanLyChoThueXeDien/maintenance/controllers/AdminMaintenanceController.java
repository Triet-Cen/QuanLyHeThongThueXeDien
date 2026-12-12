package com.example.QuanLyChoThueXeDien.maintenance.controllers;

import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceFilter;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceService;
import com.example.QuanLyChoThueXeDien.station.services.StationService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/admin/maintenance")
@RequiredArgsConstructor
public class AdminMaintenanceController {

    private final MaintenanceService maintenanceService;
    private final StationService stationService;

    @GetMapping
    public String list(@RequestParam(name = "status", defaultValue = "ALL") String status,
                       @RequestParam(name = "station", required = false) Integer station,
                       @RequestParam(name = "from", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(name = "to", required = false)
                       @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(name = "q", defaultValue = "") String query,
                       Principal principal,
                       Model model) {
        String email = principal.getName();
        model.addAttribute("status", status);
        model.addAttribute("station", station);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("q", query.strip());
        model.addAttribute("stations", stationService.findAll());

        try {
            model.addAttribute("maintenances", maintenanceService.list(email, new MaintenanceFilter(
                    "ALL".equals(status) ? null : status, station, from, to, query)));
        } catch (IllegalArgumentException exception) {
            model.addAttribute("maintenances", List.of());
            model.addAttribute("errorMessage", exception.getMessage());
        }
        model.addAttribute("openableVehicles", maintenanceService.openableVehicles(email));
        return "admin/maintenance/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Integer id, Principal principal, Model model) {
        model.addAttribute("selected", maintenanceService.detail(principal.getName(), id));
        return "admin/maintenance/detail";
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
            return "redirect:/admin/maintenance/" + id;
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
            redirect.addFlashAttribute("openReason", reason);
            redirect.addFlashAttribute("openVehicleId", vehicleId);
        } catch (ConcurrencyFailureException | DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Xe đang được xử lý hoặc dữ liệu đã thay đổi. Vui lòng tải lại.");
        }
        return "redirect:/admin/maintenance";
    }

    @PostMapping("/{id}/start")
    public String start(@PathVariable Integer id, Principal principal, RedirectAttributes redirect) {
        try {
            maintenanceService.start(principal.getName(), id);
            redirect.addFlashAttribute("successMessage", "Phiếu #" + id + " đã chuyển sang Đang thực hiện.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        } catch (ConcurrencyFailureException | DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Phiếu đang được xử lý. Vui lòng tải lại.");
        }
        return "redirect:/admin/maintenance/" + id;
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
        return "redirect:/admin/maintenance/" + id;
    }
}
