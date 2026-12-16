package com.example.QuanLyChoThueXeDien.admin.controllers;

import com.example.QuanLyChoThueXeDien.admin.repositories.AdminAccountRepository;
import com.example.QuanLyChoThueXeDien.admin.services.AdminAccountService;
import com.example.QuanLyChoThueXeDien.auth.entities.AccountStatus;
import java.security.Principal;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/accounts")
@RequiredArgsConstructor
public class AdminAccountController {
    private final AdminAccountRepository accounts;
    private final AdminAccountService service;

    @ModelAttribute
    void common(Principal principal,Model model) {
        model.addAttribute("adminName",principal.getName());
        model.addAttribute("roles",AdminAccountRepository.ROLES);
    }

    @GetMapping
    String list(@RequestParam(defaultValue="") String role,@RequestParam(defaultValue="") String status,
                @RequestParam(defaultValue="") String keyword,Model model) {
        model.addAttribute("accounts",accounts.search(role,status,keyword));
        return "admin/account/accounts";
    }

    @GetMapping("/{id}")
    String detail(@PathVariable int id,Model model) {
        var account=accounts.account(id);
        model.addAttribute("a",account);
        model.addAttribute("locked",!AccountStatus.ACTIVE.equalsIgnoreCase((String) account.get("TrangThai")));
        model.addAttribute("openRentals",accounts.countOpenRentals(id));
        return "admin/account/account-detail";
    }

    @PostMapping("/{id}/lock")
    String lock(@PathVariable int id,@RequestParam(defaultValue="") String reason,Principal principal,RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("successMessage",service.lock(id,reason,principal.getName())
                ? "Đã khóa tài khoản." : "Tài khoản đã bị khóa trước đó.");
        } catch(IllegalArgumentException | IllegalStateException e) { redirect.addFlashAttribute("errorMessage",e.getMessage()); }
        return "redirect:/admin/accounts/"+id;
    }

    @PostMapping("/{id}/unlock")
    String unlock(@PathVariable int id,Principal principal,RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("successMessage",service.unlock(id,principal.getName())
                ? "Đã mở khóa tài khoản." : "Tài khoản đã được mở khóa trước đó.");
        } catch(IllegalArgumentException e) { redirect.addFlashAttribute("errorMessage",e.getMessage()); }
        return "redirect:/admin/accounts/"+id;
    }
}
