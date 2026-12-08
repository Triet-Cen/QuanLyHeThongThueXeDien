package com.example.QuanLyChoThueXeDien.returning;

import com.example.QuanLyChoThueXeDien.returning.dtos.ReturnForm;
import com.example.QuanLyChoThueXeDien.returning.entities.ReturningReport;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ReturnFormTests {

    private ReturnForm normalForm() {
        ReturnForm form = new ReturnForm();
        form.setReturnedAt(LocalDateTime.of(2026, 12, 7, 10, 0));
        form.setBatteryLevel(new BigDecimal("90"));
        form.setVehicleCondition(ReturningReport.NORMAL);
        return form;
    }

    private ReturnForm damagedForm() {
        ReturnForm form = normalForm();
        form.setVehicleCondition(ReturningReport.DAMAGED);
        form.setNotes("Trầy cản sau");
        form.setDamageSeverity("MEDIUM");
        form.setDamageFee(new BigDecimal("500000"));
        return form;
    }

    @Test
    void normalNoDamageFeePasses() {
        assertDoesNotThrow(() -> normalForm().validate());
    }

    @Test
    void damagedValidPasses() {
        assertDoesNotThrow(() -> damagedForm().validate());
    }

    @Test
    void damagedMissingSeverityRejected() {
        ReturnForm form = damagedForm();
        form.setDamageSeverity(null);
        assertThrows(IllegalArgumentException.class, form::validate);
    }

    @Test
    void damagedNegativeFeeRejected() {
        ReturnForm form = damagedForm();
        form.setDamageFee(new BigDecimal("-1"));
        assertThrows(IllegalArgumentException.class, form::validate);
    }

    @Test
    void normalWithFeeRejected() {
        ReturnForm form = normalForm();
        form.setDamageFee(new BigDecimal("100"));
        assertThrows(IllegalArgumentException.class, form::validate);
    }

    @Test
    void roundedDamageFeeHalfUp() {
        ReturnForm form = damagedForm();
        form.setDamageFee(new BigDecimal("1500.5"));
        assertEquals(new BigDecimal("1501"), form.roundedDamageFee());

        assertEquals(BigDecimal.ZERO, normalForm().roundedDamageFee());
    }
}
