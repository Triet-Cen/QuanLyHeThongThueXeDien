package com.example.QuanLyChoThueXeDien.admin.controllers;

import com.example.QuanLyChoThueXeDien.admin.dtos.StaffForm;
import com.example.QuanLyChoThueXeDien.admin.repositories.AdminStaffRepository;
import com.example.QuanLyChoThueXeDien.admin.services.AdminStaffService;
import jakarta.validation.groups.Default;
import java.security.Principal;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/staff")
@RequiredArgsConstructor
public class AdminStaffController {
    private final AdminStaffRepository staff;
    private final AdminStaffService service;

    @ModelAttribute
    void common(Principal principal,Model model) { model.addAttribute("adminName",principal.getName()); }

    @GetMapping
    String list(@RequestParam(defaultValue="") String keyword,@RequestParam(required=false) Integer stationId,
                @RequestParam(defaultValue="") String workStatus,Model model) {
        model.addAttribute("staffList",staff.search(keyword,stationId,workStatus));
        model.addAttribute("stations",staff.activeStations());
        return "admin/staff/list";
    }

    @GetMapping("/new")
    String createForm(Model model) {
        model.addAttribute("staffForm",new StaffForm());
        return form(null,model);
    }

    @PostMapping
    String create(@Validated({Default.class,StaffForm.Create.class}) @ModelAttribute("staffForm") StaffForm form,BindingResult result,
                  Principal principal,Model model,RedirectAttributes redirect) {
        if(result.hasErrors()) return form(null,model);
        try {
            service.create(form,principal.getName());
        } catch(IllegalArgumentException e) { result.reject("staff.save",e.getMessage()); return form(null,model); }
        redirect.addFlashAttribute("successMessage","Đã thêm nhân viên.");
        return "redirect:/admin/staff";
    }

    @GetMapping("/{id}")
    String detail(@PathVariable int id,Model model,RedirectAttributes redirect) {
        var row=staff.findById(id);
        if(row.isEmpty()) return missing(redirect);
        model.addAttribute("staff",row.get());
        model.addAttribute("documents",staff.countDocuments(id));
        return "admin/staff/detail";
    }

    @GetMapping("/{id}/edit")
    String editForm(@PathVariable int id,Model model,RedirectAttributes redirect) {
        var row=staff.findById(id);
        if(row.isEmpty()) return missing(redirect);
        var form=new StaffForm();
        form.setFullName((String) row.get().get("HoTen"));
        form.setPhone((String) row.get().get("SoDienThoai"));
        form.setStationId((Integer) row.get().get("MaTram"));
        model.addAttribute("staffForm",form);
        return form(row.get(),model);
    }

    @PostMapping("/{id}")
    String update(@PathVariable int id,@Validated @ModelAttribute("staffForm") StaffForm form,BindingResult result,
                  Principal principal,Model model,RedirectAttributes redirect) {
        var row=staff.findById(id);
        if(row.isEmpty()) return missing(redirect);
        if(result.hasErrors()) return form(row.get(),model);
        try {
            service.update(id,form,principal.getName());
        } catch(IllegalArgumentException e) { result.reject("staff.save",e.getMessage()); return form(row.get(),model); }
        redirect.addFlashAttribute("successMessage","Đã cập nhật nhân viên.");
        return "redirect:/admin/staff/"+id;
    }

    @PostMapping("/{id}/resign")
    String resign(@PathVariable int id,Principal principal,RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("successMessage",service.resign(id,principal.getName())
                ? "Đã cho nhân viên nghỉ việc và khóa tài khoản." : "Nhân viên đã nghỉ việc trước đó.");
        } catch(IllegalArgumentException e) { return missing(redirect); }
        return "redirect:/admin/staff/"+id;
    }

    @PostMapping("/{id}/reinstate")
    String reinstate(@PathVariable int id,Principal principal,RedirectAttributes redirect) {
        try {
            redirect.addFlashAttribute("successMessage",service.reinstate(id,principal.getName())
                ? "Đã nhận nhân viên làm việc lại và mở khóa tài khoản." : "Nhân viên đã được nhận lại trước đó.");
        } catch(IllegalArgumentException e) { return missing(redirect); }
        return "redirect:/admin/staff/"+id;
    }

    private String form(Map<String,Object> row,Model model) {
        model.addAttribute("staff",row);
        model.addAttribute("stations",staff.activeStations());
        return "admin/staff/form";
    }

    private String missing(RedirectAttributes redirect) {
        redirect.addFlashAttribute("errorMessage","Nhân viên không tồn tại.");
        return "redirect:/admin/staff";
    }
}
