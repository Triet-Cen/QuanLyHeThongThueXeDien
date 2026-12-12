package com.example.QuanLyChoThueXeDien.maintenance.entities;

import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;


@Entity
@Table(name = "bao_tri_xe")
@Getter
@Setter
public class VehicleMaintenance {
    public static final String PENDING = "PENDING";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String COMPLETED = "COMPLETED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaBaoTri")
    private Integer maintenanceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaXe", nullable = false)
    private Vehicle vehicle;


    @Column(name = "MaSuCo")
    private Integer incidentId;

    @Column(name = "LyDoBaoTri", nullable = false, columnDefinition = "TEXT")
    private String reason;

    @Column(name = "NgayBatDau", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "NgayHoanTat")
    private LocalDateTime completedAt;

    @Column(name = "MucPinSauBaoTri", precision = 5, scale = 2)
    private BigDecimal batteryAfter;


    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "MaNVXacNhan")
    private LicenseVerifier confirmedBy;

    @Column(name = "TrangThaiBaoTri", nullable = false)
    private String status;
}
