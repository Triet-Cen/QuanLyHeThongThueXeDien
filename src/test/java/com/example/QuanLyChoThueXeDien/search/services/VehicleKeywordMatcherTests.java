package com.example.QuanLyChoThueXeDien.search.services;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.category.entities.VehicleCategory;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VehicleKeywordMatcherTests {

    private static VehicleModel model(String name, String brand, int seats, String category, String desc) {
        VehicleCategory c = new VehicleCategory();
        c.setCategoryName(category);
        VehicleModel m = new VehicleModel();
        m.updateDetails(name, brand, seats, desc, c);
        return m;
    }

    @Test
    void matchesSeatsSynonymsAndNoAccent() {
        VehicleModel m6 = model("BYD M6", "BYD", 7, "MPV", "Ô tô thuần điện MPV 7 chỗ, phù hợp gia đình.");
        VehicleModel vf5 = model("VF 5", "VinFast", 5, "SUV điện", null);

        assertTrue(VehicleKeywordMatcher.matches(m6, "xe 7 chỗ"));
        assertTrue(VehicleKeywordMatcher.matches(m6, "xe da dung"));
        assertTrue(VehicleKeywordMatcher.matches(m6, "gia đình"));
        assertFalse(VehicleKeywordMatcher.matches(m6, "xe 5 chỗ"));
        assertTrue(VehicleKeywordMatcher.matches(vf5, "gầm cao 5 chỗ"));
        assertTrue(VehicleKeywordMatcher.matches(vf5, "xe vin"));
        assertFalse(VehicleKeywordMatcher.matches(vf5, "xe đa dụng"));
        assertTrue(VehicleKeywordMatcher.matches(vf5, "  "));
        assertTrue(VehicleKeywordMatcher.matches(vf5, "phương tiện"));
        assertTrue(VehicleKeywordMatcher.matches(m6, "phương tiện 7 chỗ"));
        assertTrue(VehicleKeywordMatcher.matches(vf5, "electric car"));
        assertTrue(VehicleKeywordMatcher.matches(m6, "7-seater family car"));
        assertFalse(VehicleKeywordMatcher.matches(vf5, "7 seats"));
        assertTrue(VehicleKeywordMatcher.matches(vf5, "VinFast SUV"));
    }
}
