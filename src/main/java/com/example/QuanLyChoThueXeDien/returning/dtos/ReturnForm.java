package com.example.QuanLyChoThueXeDien.returning.dtos;


import com.example.QuanLyChoThueXeDien.returning.entities.ReturningReport;
import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Getter
@Setter
public class ReturnForm {

    // Ô datetime-local gửi dạng 2026-12-07T10:30.
    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime returnedAt;
    private BigDecimal batteryLevel;
    private String vehicleCondition;
    private String notes;
    private boolean confirmNoPhoto;
    private String damageSeverity;   // LOW | MEDIUM | HIGH, chỉ khi DAMAGED
    private BigDecimal damageFee;     // đồng, >= 0, chỉ khi DAMAGED

    public boolean isDamaged() {
        return ReturningReport.DAMAGED.equals(vehicleCondition);
    }

    public void validate() {
        if (returnedAt == null) {
            throw new IllegalArgumentException("Vui lòng nhập thời gian trả xe thực tế.");
        }

        if (batteryLevel == null || batteryLevel.signum() < 0
                || batteryLevel.compareTo(new BigDecimal("100")) > 0
                || batteryLevel.scale() > 2) {
            throw new IllegalArgumentException(
                    "Mức pin khi trả phải từ 0 đến 100, tối đa 2 chữ số thập phân.");
        }

        if (!ReturningReport.NORMAL.equals(vehicleCondition) && !isDamaged()) {
            throw new IllegalArgumentException("Vui lòng chọn tình trạng xe.");
        }

        if (notes != null && notes.length() > 4000) {
            throw new IllegalArgumentException("Ghi chú tối đa 4000 ký tự.");
        }

        // Xe hư hỏng phải có mô tả để lập sự cố có căn cứ (plan 5.2 bước 3).
        if (isDamaged() && (notes == null || notes.isBlank())) {
            throw new IllegalArgumentException("Xe hư hỏng cần mô tả tình trạng trong ghi chú.");
        }

        if (isDamaged()) {
            // So sánh null-safe: damageSeverity null cũng rơi vào nhánh báo lỗi, không NPE.
            if (!"LOW".equals(damageSeverity) && !"MEDIUM".equals(damageSeverity)
                    && !"HIGH".equals(damageSeverity)) {
                throw new IllegalArgumentException("Vui lòng chọn mức độ hư hỏng.");
            }
            if (damageFee == null || damageFee.signum() < 0) {
                throw new IllegalArgumentException("Phí hư hỏng phải từ 0 trở lên.");
            }
        } else if (damageFee != null && damageFee.signum() != 0) {
            throw new IllegalArgumentException("Xe bình thường không có phí hư hỏng.");
        }
    }

    // Chuẩn hóa về số nguyên đồng, HALF_UP; xe bình thường thì 0đ.
    public BigDecimal roundedDamageFee() {
        return isDamaged() ? damageFee.setScale(0, RoundingMode.HALF_UP) : BigDecimal.ZERO;
    }

}
