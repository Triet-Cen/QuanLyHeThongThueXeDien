package com.example.QuanLyChoThueXeDien.returning.entities;


import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bien_ban_tra_xe")
@Getter
@Setter
public class ReturningReport {
    public static final String NORMAL = "NORMAL";
    public static final String DAMAGED = "DAMAGED";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaBBTra")
    private Integer reportId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaDonThue", unique = true)
    private Rental rental;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaNVNhan")
    private LicenseVerifier staff;

    // Mốc cố định để tính phí trễ; khách chờ thanh toán lâu cũng không tăng phí.
    @Column(name = "ThoiGianTraThucTe", nullable = false)
    private LocalDateTime returnedAt;

    @Column(name = "MucPinKhiTra", nullable = false, precision = 5, scale = 2)
    private BigDecimal batteryLevel;

    @Column(name = "TinhTrangXe", nullable = false, columnDefinition = "TEXT")
    private String vehicleCondition;

    @Column(name = "GhiChu", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "DuongDanHinhAnh", length = 2048)
    private String imageFolder;


}
