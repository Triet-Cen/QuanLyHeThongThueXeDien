package com.example.QuanLyChoThueXeDien.returning.controllers;

import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.returning.dtos.ReturnForm;
import com.example.QuanLyChoThueXeDien.returning.services.StaffReturnService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.util.List;

@Controller
@RequestMapping("/staff/returns")
@RequiredArgsConstructor
public class StaffReturnController {

    private final StaffReturnService returnService;
    private final RentalClock clock;

    // 1. Danh sách đơn đang thuê của trạm; có rentalId thì hiện thêm chi tiết.
    @GetMapping
    public String list(@RequestParam(name = "query", defaultValue = "") String query,
                       @RequestParam(name = "rentalId", required = false) Integer rentalId,
                       Principal principal,
                       Model model) {
        String email = principal.getName();
        model.addAttribute("query", query.strip());
        model.addAttribute("rentals", returnService.search(email, query));
        model.addAttribute("selectedRental", null);
        // Giá trị mặc định cho ô giờ trả, theo múi giờ của RentalClock.
        model.addAttribute("now", clock.now());

        if (rentalId != null) {
            try {
                model.addAttribute("selectedRental", returnService.detail(email, rentalId));
            } catch (IllegalArgumentException exception) {
                model.addAttribute("errorMessage", exception.getMessage());
            }
        }
        return "staff/returns";
    }

    // 2. Staff xác nhận tiếp nhận xe.
    @PostMapping("/{rentalId}/receive")
    public String receive(@PathVariable Integer rentalId,
                          @ModelAttribute ReturnForm returnForm,
                          BindingResult formErrors,
                          @RequestParam(name = "returnImages", required = false) List<MultipartFile> returnImages,
                          @RequestParam(name = "query", defaultValue = "") String query,
                          Principal principal,
                          RedirectAttributes redirect) {
        try {
            if (formErrors.hasErrors()) {
                throw new IllegalArgumentException("Thông tin biên bản trả không hợp lệ. Vui lòng kiểm tra giờ trả và mức pin.");
            }
            boolean completed = returnService.receive(principal.getName(), rentalId, returnForm, returnImages);
            redirect.addFlashAttribute("successMessage", completed
                    ? "Đã nhận xe và hoàn tất đơn."
                    : "Đã tiếp nhận xe. Đơn còn phát sinh nên chưa hoàn tất.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        } catch (ConcurrencyFailureException exception) {
            redirect.addFlashAttribute("errorMessage", "Đơn hoặc xe đang được xử lý. Vui lòng tải lại và kiểm tra.");
        } catch (DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Đơn đã được tiếp nhận hoặc dữ liệu đã thay đổi. Vui lòng tải lại.");
        }

        redirect.addAttribute("query", query.strip());
        redirect.addAttribute("rentalId", rentalId);
        return "redirect:/staff/returns";
    }

    // 3. Staff xác nhận đã thu đủ tiền mặt phí phát sinh.
    @PostMapping("/{rentalId}/collect-cash")
    public String collectCash(@PathVariable Integer rentalId,
                              @RequestParam(name = "invoiceKey", defaultValue = "") String invoiceKey,
                              @RequestParam(name = "query", defaultValue = "") String query,
                              Principal principal,
                              RedirectAttributes redirect) {
        try {
            var amount = returnService.collectCash(principal.getName(), rentalId, invoiceKey);
            redirect.addFlashAttribute("successMessage",
                    "Đã ghi nhận tiền mặt " + amount.toPlainString() + "đ. Bấm Hoàn tất trả xe để kết thúc đơn.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        } catch (ConcurrencyFailureException exception) {
            redirect.addFlashAttribute("errorMessage", "Đơn đang được xử lý. Vui lòng tải lại và kiểm tra.");
        } catch (DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Dữ liệu đã thay đổi. Vui lòng tải lại.");
        }
        redirect.addAttribute("query", query.strip());
        redirect.addAttribute("rentalId", rentalId);
        return "redirect:/staff/returns";
    }

    // 4. Staff hoàn tất trả xe khi không còn phí chưa thanh toán.
    @PostMapping("/{rentalId}/complete")
    public String complete(@PathVariable Integer rentalId,
                           @RequestParam(name = "query", defaultValue = "") String query,
                           Principal principal,
                           RedirectAttributes redirect) {
        try {
            returnService.completeReturn(principal.getName(), rentalId);
            redirect.addFlashAttribute("successMessage", "Đã hoàn tất trả xe.");
        } catch (IllegalArgumentException exception) {
            redirect.addFlashAttribute("errorMessage", exception.getMessage());
        } catch (ConcurrencyFailureException exception) {
            redirect.addFlashAttribute("errorMessage", "Đơn hoặc xe đang được xử lý. Vui lòng tải lại và kiểm tra.");
        } catch (DataIntegrityViolationException exception) {
            redirect.addFlashAttribute("errorMessage", "Dữ liệu đã thay đổi. Vui lòng tải lại.");
        }
        redirect.addAttribute("query", query.strip());
        redirect.addAttribute("rentalId", rentalId);
        return "redirect:/staff/returns";
    }
}
