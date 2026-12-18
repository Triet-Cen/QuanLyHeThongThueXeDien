package com.example.QuanLyChoThueXeDien.VehicleModel.entities;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum VehicleModelImageType {
    FRONT("Mặt trước"),
    BACK("Mặt sau"),
    INTERIOR("Nội thất");

    private final String label;
}
