package com.example.QuanLyChoThueXeDien.returning.repositories;

import com.example.QuanLyChoThueXeDien.returning.entities.ReturningReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReturningReportRepository extends JpaRepository<ReturningReport, Integer> {

    Optional<ReturningReport> findByRental_RentalId(Integer rentalId);

    // Một truy vấn cho cả danh sách, tránh N+1 khi đánh dấu đơn đã tiếp nhận.
    @Query("select r.rental.rentalId from ReturningReport r where r.rental.rentalId in :rentalIds")
    List<Integer> findReceivedRentalIds(@Param("rentalIds") Collection<Integer> rentalIds);
}