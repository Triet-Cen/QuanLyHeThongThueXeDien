package com.example.QuanLyChoThueXeDien.VehicleModel.entities;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "hinh_anh_mau_xe")
@Getter
@NoArgsConstructor
public class VehicleModelImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaHinhAnh")
    private Integer imageId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaMauXe", nullable = false)
    private VehicleModel vehicleModel;

    @Column(name = "DuongDan", nullable = false, length = 2048)
    private String imageUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "LoaiHinhAnh", nullable = false, length = 20)
    private VehicleModelImageType imageType;

    public void update(VehicleModel vehicleModel, String imageUrl, VehicleModelImageType imageType) {
        this.vehicleModel = vehicleModel;
        this.imageUrl = imageUrl;
        this.imageType = imageType;
    }
}
