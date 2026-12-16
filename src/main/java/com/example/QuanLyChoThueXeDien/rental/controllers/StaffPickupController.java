package com.example.QuanLyChoThueXeDien.rental.controllers;

import com.example.QuanLyChoThueXeDien.rental.services.StaffPickupService;
import com.example.QuanLyChoThueXeDien.rental.dtos.HandoverForm;
import com.example.QuanLyChoThueXeDien.license.dtos.DrivingLicenseForm;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.validation.BindingResult;

import java.security.Principal;
import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/staff/pickup")
@RequiredArgsConstructor
public class StaffPickupController {

    private final StaffPickupService pickupService;

    // 1. Mở trang, lọc danh sách và xem chi tiết đơn được chọn.
    @GetMapping
    public String list(
            @RequestParam(name = "query", defaultValue = "") String query,

            @RequestParam(name = "pickupDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate pickupDate,

            @RequestParam(name = "rentalId", required = false) String rentalId,

            Principal principal,
            Model model
    ) {
        validatePickupDate(pickupDate);

        String email = principal.getName();
        String keyword = query.strip();

        // Giữ thông tin tài khoản và bộ lọc để hiển thị lại trên trang.
        model.addAttribute("staffEmail", email);
        model.addAttribute("query", keyword);
        model.addAttribute("pickupDate", pickupDate);
        model.addAttribute("licenseRejectReasons", StaffPickupService.LICENSE_REJECT_REASONS);

        // Danh sách ở bảng bên trái.
        model.addAttribute(
                "rentals",
                pickupService.search(email, keyword, pickupDate)
        );

        // Chưa chọn đơn thì khung bên phải để trống.
        model.addAttribute("selectedRental", null);

        // Có rentalId thì lấy đúng chi tiết đơn đó.
        if (rentalId != null && !rentalId.isBlank()) {
            try {
                Integer selectedId = parseRentalId(rentalId);

                model.addAttribute(
                        "selectedRental",
                        pickupService.detail(email, selectedId)
                );
            } catch (IllegalArgumentException exception) {
                model.addAttribute(
                        "errorMessage",
                        exception.getMessage()
                );
            }
        }

        return "staff/pickup";
    }

    // 2. Nhận thao tác Confirm hoặc No Show từ modal.
    @PostMapping
    public String handleAction(
            @RequestParam(name = "pickupAction", defaultValue = "")
            String pickupAction,

            @RequestParam(name = "rentalId", defaultValue = "")
            String rentalId,

            @RequestParam(name = "query", defaultValue = "")
            String query,

            @RequestParam(name = "pickupDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate pickupDate,

            @RequestParam(name = "handoverImages", required = false) List<MultipartFile> handoverImages,
            @RequestParam(name = "failureDescription", defaultValue = "") String failureDescription,
            @RequestParam(name = "failureSeverity", defaultValue = "") String failureSeverity,
            @RequestParam(name = "licenseRejectReason", defaultValue = "") String licenseRejectReason,
            @RequestParam(name = "licenseRejectNote", defaultValue = "") String licenseRejectNote,
            @ModelAttribute HandoverForm handoverForm,
            BindingResult handoverErrors,
            @ModelAttribute("licenseForm") DrivingLicenseForm licenseForm,
            BindingResult licenseErrors,
            Principal principal,
            RedirectAttributes redirect
    ) {
        validatePickupDate(pickupDate);

        String email = principal.getName();
        Integer selectedId = null;

        try {
            selectedId = parseRentalId(rentalId);

            switch (pickupAction) {
                case "confirm" -> {
                    if (handoverErrors.hasErrors()) {
                        throw new IllegalArgumentException("Thông tin biên bản không hợp lệ. Vui lòng kiểm tra mức pin.");
                    }
                    pickupService.confirm(email, selectedId, handoverImages, handoverForm);

                    redirect.addFlashAttribute(
                            "successMessage",
                            "Vehicle delivered successfully."
                    );
                }

                case "no-show" -> {
                    pickupService.markNoShow(email, selectedId);

                    redirect.addFlashAttribute(
                            "successMessage",
                            "Rental marked as NO_SHOW successfully."
                    );
                }

                case "vehicle-failure" -> {
                    pickupService.reportVehicleFailure(email, selectedId, failureDescription, failureSeverity);

                    redirect.addFlashAttribute(
                            "successMessage",
                            "Đã ghi nhận sự cố, xe chuyển sang Bảo trì. Admin sẽ xử lý hủy đơn do doanh nghiệp."
                    );
                }

                case "verify-license" -> {
                    if (licenseErrors.hasErrors()) {
                        throw new IllegalArgumentException("Ngày cấp hoặc ngày hết hạn GPLX không hợp lệ.");
                    }
                    pickupService.verifyLicense(email, selectedId, licenseForm);
                    redirect.addFlashAttribute("successMessage", "Đã xác minh GPLX tại trạm. Có thể giao xe.");
                }

                case "reject-license" -> {
                    pickupService.rejectForLicense(email, selectedId, licenseRejectReason, licenseRejectNote);
                    redirect.addFlashAttribute("successMessage", "Đã từ chối giao xe do GPLX. Đơn đã hủy, không hoàn tiền.");
                }

                default -> throw new IllegalArgumentException(
                        "Thao tác không hợp lệ."
                );
            }
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute(
                    "errorMessage",
                    exception.getMessage()
            );
        } catch (ConcurrencyFailureException exception) {
            redirect.addFlashAttribute(
                    "errorMessage",
                    "Đơn hoặc xe đang được xử lý. Vui lòng tải lại và kiểm tra."
            );
        } catch (DataIntegrityViolationException exception) {
            redirect.addFlashAttribute(
                    "errorMessage",
                    "Không thể lưu thay đổi. Vui lòng tải lại và kiểm tra đơn."
            );
        }

        // Giữ bộ lọc khi quay lại trang.
        redirect.addAttribute("query", query.strip());

        if (pickupDate != null) {
            redirect.addAttribute("pickupDate", pickupDate.toString());
        }

        // Giữ đơn vừa thao tác để tiếp tục hiển thị detail.
        if (selectedId != null) {
            redirect.addAttribute("rentalId", selectedId);
        }

        return "redirect:/staff/pickup";
    }

    // 3. Chuyển ID từ request thành số nguyên dương.
    private Integer parseRentalId(String value) {
        try {
            int id = Integer.parseInt(value.strip());

            if (id <= 0) {
                throw new NumberFormatException();
            }

            return id;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    "Mã đơn thuê không hợp lệ."
            );
        }
    }

    // 4. Kiểm tra miền ngày tương ứng với service.
    private void validatePickupDate(LocalDate pickupDate) {
        if (pickupDate != null
                && (pickupDate.getYear() < 1000
                || pickupDate.getYear() >= 9999)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Ngày nhận xe không hợp lệ."
            );
        }
    }
}
