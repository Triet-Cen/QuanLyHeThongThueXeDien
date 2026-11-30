package com.example.QuanLyChoThueXeDien.rental.entities;

import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "bien_ban_giao_xe")
@Getter
@Setter
public class HandoverReport {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "MaBBGiao")
    private Integer reportId;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaDonThue", unique = true)
    private Rental rental;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "MaNVGiao")
    private LicenseVerifier staff;

    @Column(name = "ThoiGianGiaoThucTe", nullable = false)
    private LocalDateTime handedOverAt;

    @Column(name = "MucPinKhiGiao", nullable = false, precision = 5, scale = 2)
    private BigDecimal batteryLevel;

    @Column(name = "TinhTrangNoiThat", nullable = false, columnDefinition = "TEXT")
    private String interiorCondition;

    @Column(name = "TinhTrangNgoaiThat", nullable = false, columnDefinition = "TEXT")
    private String exteriorCondition;

    @Column(name = "GhiChu", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "DuongDanHinhAnh", nullable = false, length = 2048)
    private String imageFolder;
}
