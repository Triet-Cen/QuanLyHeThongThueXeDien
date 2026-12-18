package com.example.QuanLyChoThueXeDien.VehicleModel.controllers;

import com.example.QuanLyChoThueXeDien.VehicleModel.dtos.VehicleModelImageForm;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImage;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImageType;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelImageService;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;

@Controller
@RequestMapping("/admin/model-images")
@RequiredArgsConstructor
public class AdminVehicleModelImageController {

    private final VehicleModelImageService imageService;
    private final VehicleModelService modelService;

    @ModelAttribute("adminName")
    public String adminName(Principal principal) {
        return principal.getName();
    }

    @GetMapping
    public String list(@RequestParam(value = "keyword", required = false) String keyword,
                       @RequestParam(value = "modelId", required = false) Integer modelId,
                       @RequestParam(value = "imageType", required = false) VehicleModelImageType imageType,
                       Model model) {
        model.addAttribute("images", imageService.search(keyword, modelId, imageType));
        model.addAttribute("keyword", keyword);
        model.addAttribute("modelId", modelId);
        model.addAttribute("imageType", imageType);
        addOptions(model);
        return "admin/catalog/model-images";
    }

    @GetMapping("/new")
    public String showCreateForm(@RequestParam(value = "modelId", required = false) Integer modelId, Model model) {
        VehicleModelImageForm form = new VehicleModelImageForm();
        form.setModelId(modelId);
        model.addAttribute("vehicleModelImageForm", form);
        return renderForm(null, model);
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable("id") Integer id, Model model, RedirectAttributes redirectAttributes) {
        VehicleModelImage image = imageService.findById(id).orElse(null);
        if (image == null) {
            return notFound(redirectAttributes);
        }
        model.addAttribute("image", image);
        return "admin/catalog/model-image-detail";
    }

    @GetMapping("/{id}/edit")
    public String showEditForm(@PathVariable("id") Integer id, Model model, RedirectAttributes redirectAttributes) {
        VehicleModelImage image = imageService.findById(id).orElse(null);
        if (image == null) {
            return notFound(redirectAttributes);
        }
        VehicleModelImageForm form = new VehicleModelImageForm();
        form.setModelId(image.getVehicleModel().getModelId());
        form.setImageType(image.getImageType());
        model.addAttribute("vehicleModelImageForm", form);
        return renderForm(id, model);
    }

    @PostMapping({"", "/{id}"})
    public String save(@PathVariable(value = "id", required = false) Integer id,
                       @Valid @ModelAttribute("vehicleModelImageForm") VehicleModelImageForm form,
                       BindingResult result,
                       Model model,
                       RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            return renderForm(id, model);
        }
        try {
            imageService.save(id, form);
        } catch (IllegalArgumentException exception) {
            result.reject("image.save", exception.getMessage());
            return renderForm(id, model);
        } catch (DataIntegrityViolationException exception) {
            result.reject("image.save", "Không thể lưu hình ảnh. Hãy kiểm tra lại mẫu xe đã chọn.");
            return renderForm(id, model);
        }
        redirectAttributes.addFlashAttribute("successMessage",
                id == null ? "Đã thêm hình ảnh mẫu xe." : "Đã cập nhật hình ảnh mẫu xe.");
        return "redirect:/admin/model-images";
    }

    @PostMapping("/{id}/delete")
    public String delete(@PathVariable("id") Integer id, RedirectAttributes redirectAttributes) {
        try {
            imageService.delete(id);
            redirectAttributes.addFlashAttribute("successMessage", "Đã xóa hình ảnh mẫu xe.");
        } catch (IllegalArgumentException exception) {
            redirectAttributes.addFlashAttribute("errorMessage", exception.getMessage());
        }
        return "redirect:/admin/model-images";
    }

    private String notFound(RedirectAttributes redirectAttributes) {
        redirectAttributes.addFlashAttribute("errorMessage", "Không tìm thấy hình ảnh mẫu xe.");
        return "redirect:/admin/model-images";
    }

    private String renderForm(Integer id, Model model) {
        model.addAttribute("imageId", id);
        model.addAttribute("currentImage", id == null ? null : imageService.findById(id).orElse(null));
        addOptions(model);
        return "admin/catalog/model-image-form";
    }

    private void addOptions(Model model) {
        model.addAttribute("vehicleModels", modelService.findAll());
        model.addAttribute("imageTypes", VehicleModelImageType.values());
    }
}
