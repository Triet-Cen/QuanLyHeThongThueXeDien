package com.example.QuanLyChoThueXeDien.rental.dtos;

import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
public class HandoverForm {
    private BigDecimal batteryLevel;
    private String interiorCondition;
    private String exteriorCondition;
    private String notes;

    public void validate() {
        if (batteryLevel == null || batteryLevel.signum() < 0
                || batteryLevel.compareTo(new BigDecimal("100")) > 0 || batteryLevel.scale() > 2) {
            throw new IllegalArgumentException("Mức pin khi giao phải từ 0 đến 100, tối đa 2 chữ số thập phân.");
        }
        if (interiorCondition == null || interiorCondition.isBlank() || interiorCondition.length() > 4000
                || exteriorCondition == null || exteriorCondition.isBlank() || exteriorCondition.length() > 4000) {
            throw new IllegalArgumentException("Vui lòng nhập tình trạng nội thất và ngoại thất, tối đa 4000 ký tự mỗi mục.");
        }
        if (notes != null && notes.length() > 4000) {
            throw new IllegalArgumentException("Ghi chú tối đa 4000 ký tự.");
        }
    }
}
