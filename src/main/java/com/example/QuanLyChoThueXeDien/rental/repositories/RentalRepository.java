package com.example.QuanLyChoThueXeDien.rental.repositories;

import com.example.QuanLyChoThueXeDien.rental.entities.HandoverReport;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.*;

public interface RentalRepository extends JpaRepository<Rental, Integer> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.rentalId = :id")
    Optional<Rental> findForUpdate(@Param("id") Integer id);


    // Require 24 hours between rentals in either order; read current holds after locking the vehicle.
    @Query(value = """
        select r.* from don_thue_xe r where r.MaXe = :vehicleId
        and r.ThoiGianNhanDuKien < timestampadd(DAY, 1, :endAt)
        and timestampadd(DAY, 1, r.ThoiGianTraDuKien) > :startAt
        and (upper(r.TrangThaiDon) in ('BOOKED','RENTED','COMPLETED') or
          (upper(r.TrangThaiDon) in ('PENDING_PAYMENT','CHỜ THANH TOÁN') and r.ThoiHanGiuCho > :now))
        order by r.MaDonThue
        for update
        """, nativeQuery = true)
    List<Rental> conflicting(@Param("vehicleId") Integer vehicleId, @Param("startAt") LocalDateTime startAt,
        @Param("endAt") LocalDateTime endAt, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from Rental r where r.couponCode = :code
        and upper(r.status) in ('PENDING_PAYMENT','CHỜ THANH TOÁN') and r.holdExpiresAt > :now
        """)
    List<Rental> activeCouponHolds(@Param("code") String code, @Param("now") LocalDateTime now);

    @Query("""
        select count(r) from Rental r where r.couponCode = :code
        and upper(r.status) in ('PENDING_PAYMENT','CHỜ THANH TOÁN') and r.holdExpiresAt > :now
        """)
    long countCouponHolds(@Param("code") String code, @Param("now") LocalDateTime now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select r from Rental r where r.vehicle.vehicleId = :vehicleId
        and upper(r.status) = 'RENTED' and r.endAt <= :now
        """)
    List<Rental> overdueRentals(@Param("vehicleId") Integer vehicleId, @Param("now") LocalDateTime now);

    @Query("""
        select r.rentalId from Rental r where upper(r.status) in ('PENDING_PAYMENT','CHỜ THANH TOÁN')
        and r.holdExpiresAt <= :now order by r.rentalId
        """)
    List<Integer> expiredIds(@Param("now") LocalDateTime now, Pageable page);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.vehicleModel", "pickupStation"})
    @Query("select r from Rental r where r.customer.CustomerId = :customerId order by r.rentalId desc")
    List<Rental> findForCustomer(@Param("customerId") Integer customerId);

    @EntityGraph(attributePaths = {
            "customer",
            "customer.account",
            "vehicle",
            "vehicle.vehicleModel",
            "pickupStation"
    })
    @Query("""
        select r from Rental r
        where upper(r.status) = 'BOOKED'
          and r.pickupStation.stationId = :stationId
          and (
              :keyword = ''
              or r.rentalId = :searchedId
              or locate(lower(:keyword), lower(r.customer.fullName)) > 0
              or locate(lower(:keyword), lower(r.customer.account.email)) > 0
              or locate(:keyword, r.customer.phone) > 0
          )
          and (:fromAt is null or r.startAt >= :fromAt)
          and (:toAt is null or r.startAt < :toAt)
        order by r.startAt asc, r.createdAt asc, r.rentalId asc
        """)
    List<Rental> searchPickup(
            @Param("stationId") Integer stationId,
            @Param("keyword") String keyword,
            @Param("searchedId") Integer searchedId,
            @Param("fromAt") LocalDateTime fromAt,
            @Param("toAt") LocalDateTime toAt
    );

    @EntityGraph(attributePaths = {
            "customer",
            "customer.account",
            "vehicle",
            "vehicle.vehicleModel",
            "pickupStation"
    })
    @Query("select r from Rental r where r.rentalId = :id")
    Optional<Rental> findPickupDetail(@Param("id") Integer id);

    @EntityGraph(attributePaths = {"customer", "pickupStation"})
    @Query("select r from Rental r where r.vehicle.vehicleId = :vehicleId and upper(r.status) = 'BOOKED' order by r.startAt asc, r.rentalId asc")
    List<Rental> findBookedByVehicle(@Param("vehicleId") Integer vehicleId);

    // Đọc trạng thái mới nhất của những đơn khác đang giữ cùng xe; rentalId null = lấy mọi đơn.
    @Query(value = """
        select upper(TrangThaiDon)
        from don_thue_xe
        where MaXe = :vehicleId
          and (:rentalId is null or MaDonThue <> :rentalId)
          and upper(TrangThaiDon) in ('BOOKED', 'RENTED')
        order by MaDonThue
        for update
        """, nativeQuery = true)
    List<String> findOtherPickupStatuses(
            @Param("vehicleId") Integer vehicleId,
            @Param("rentalId") Integer rentalId
    );

    // Kiểm tra đơn đã có biên bản giao xe chưa.
    @Query(value = """
        select MaBBGiao
        from bien_ban_giao_xe
        where MaDonThue = :rentalId
        for update
        """, nativeQuery = true)
    List<Integer> findPickupHandoverIds(
            @Param("rentalId") Integer rentalId
    );



    // Đơn đang thuê thuộc trạm nhận của Staff, sắp theo giờ hẹn trả.
    @EntityGraph(attributePaths = {
            "customer", "customer.account", "vehicle", "vehicle.vehicleModel", "pickupStation"
    })
    @Query("""
        select r from Rental r
        where upper(r.status) = 'RENTED'
          and r.pickupStation.stationId = :stationId
          and (
              :keyword = ''
              or r.rentalId = :searchedId
              or locate(lower(:keyword), lower(r.vehicle.licensePlate)) > 0
              or locate(lower(:keyword), lower(r.customer.fullName)) > 0
              or locate(:keyword, r.customer.phone) > 0
          )
        order by r.endAt asc, r.rentalId asc
        """)
    List<Rental> searchReturns(
            @Param("stationId") Integer stationId,
            @Param("keyword") String keyword,
            @Param("searchedId") Integer searchedId
    );

    @Query("select h from HandoverReport h where h.rental.rentalId = :rentalId")
    Optional<HandoverReport> findHandover(@Param("rentalId") Integer rentalId);
}
