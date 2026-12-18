package com.example.QuanLyChoThueXeDien.vehicle.controllers;


import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelImageService;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelService;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import com.example.QuanLyChoThueXeDien.search.services.VehicleSearchService;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import java.security.Principal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.stream.Collectors;

@Controller
public class CustomerVehicleModelController {

    private final VehicleModelService modelService;
    private final VehicleService vehicleService;
    private final VehicleSearchService searchService;
    private final RentalQuoteService rentalQuoteService;
    private final VehicleModelImageService imageService;


    public CustomerVehicleModelController(VehicleModelService modelService,
                                          VehicleService vehicleService,
                                          VehicleSearchService searchService,
                                          RentalQuoteService rentalQuoteService,
                                          VehicleModelImageService imageService) {
        this.modelService = modelService;
        this.vehicleService = vehicleService;
        this.searchService = searchService;
        this.rentalQuoteService = rentalQuoteService;
        this.imageService = imageService;
    }

    @GetMapping("/models/{id}")
    public  String detail (
            @PathVariable("id") Integer id,
            Principal principal,
            Model model
    )
    {
        VehicleModel vehicleModel= modelService.findForEdit(id)
                .filter(item->"ACTIVE".equals(item.getModelStatus()))
                .filter(item->
                        "ACTIVE".equals(item.getCategory().getCategoryStatus()))
                .orElseThrow(()-> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Mẫu xe không tồn tại"
                ));

        LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

        model.addAttribute("email", principal == null ? null : principal.getName());
        model.addAttribute("vehicleModel", vehicleModel);
        model.addAttribute("modelImages", imageService.findByModel(id));
        var vehicles = vehicleService.findByModelId(id);
        model.addAttribute("vehicles", vehicles);
        model.addAttribute("readyByStation", vehicles.stream()
                .filter(vehicle -> "AVAILABLE".equalsIgnoreCase(vehicle.getVehicleStatus()))
                .collect(Collectors.groupingBy(vehicle -> vehicle.getStation().getStationId(), Collectors.counting())));
        model.addAttribute("dailyRate", rentalQuoteService.displayDailyRates(today).get(id));
        model.addAttribute("stations", searchService.bookingStations(id));

        return "user/model-detail";
    }
}
