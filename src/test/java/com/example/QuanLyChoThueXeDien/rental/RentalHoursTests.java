package com.example.QuanLyChoThueXeDien.rental;

import com.example.QuanLyChoThueXeDien.rental.dtos.BookingForm;
import com.example.QuanLyChoThueXeDien.rental.services.BookingService;
import com.example.QuanLyChoThueXeDien.rental.services.RentalHours;
import com.example.QuanLyChoThueXeDien.search.dtos.VehicleSearchForm;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class RentalHoursTests {
    @ParameterizedTest
    @CsvSource({"07:29,false", "07:30,true", "11:30,true", "11:31,false", "12:00,false", "13:00,true", "17:00,true", "17:01,false"})
    void openingHoursIncludeBothEnds(LocalTime time, boolean open) {
        assertEquals(open, RentalHours.isWithinOpeningHours(time));
    }

    @Test void searchFormRejectsPickupOrReturnOutsideOpeningHours() {
        var form = new VehicleSearchForm();
        form.setStationId(1);
        assertFalse(messages(form).contains(RentalHours.MESSAGE));
        form.setStartAt(LocalDateTime.of(2030, 1, 2, 8, 0)); form.setEndAt(LocalDateTime.of(2030, 1, 3, 17, 0));
        assertEquals(List.of(), messages(form));
        form.setStartAt(LocalDateTime.of(2030, 1, 2, 12, 0));
        assertEquals(List.of(RentalHours.MESSAGE), messages(form));
        form.setStartAt(LocalDateTime.of(2030, 1, 2, 8, 0)); form.setEndAt(LocalDateTime.of(2030, 1, 3, 17, 30));
        assertEquals(List.of(RentalHours.MESSAGE), messages(form));
    }

    @Test void bookingServiceRejectsScheduleOutsideOpeningHours() {
        var form = new BookingForm();
        form.setStationId(1);
        form.setStartAt(LocalDateTime.of(2030, 1, 2, 8, 0)); form.setEndAt(LocalDateTime.of(2030, 1, 3, 12, 0));
        var error = assertThrows(IllegalArgumentException.class,
            () -> BookingService.validateTime(form, LocalDateTime.of(2030, 1, 1, 8, 0)));
        assertEquals(RentalHours.MESSAGE, error.getMessage());
    }

    private static List<String> messages(VehicleSearchForm form) {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            return factory.getValidator().validate(form).stream().map(violation -> violation.getMessage()).toList();
        }
    }
}
