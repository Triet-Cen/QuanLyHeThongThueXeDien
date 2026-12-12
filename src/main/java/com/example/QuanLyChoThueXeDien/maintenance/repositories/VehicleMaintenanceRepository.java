package com.example.QuanLyChoThueXeDien.maintenance.repositories;

import com.example.QuanLyChoThueXeDien.maintenance.entities.VehicleMaintenance;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface VehicleMaintenanceRepository extends JpaRepository<VehicleMaintenance, Integer> {

    // Khóa các phiếu chưa hoàn tất của xe; gọi sau khi đã khóa xe (thứ tự xe → phiếu → đơn).
    @Query(value = """
        select MaBaoTri
        from bao_tri_xe
        where MaXe = :vehicleId
          and NgayHoanTat is null
        order by MaBaoTri
        for update
        """, nativeQuery = true)
    List<Integer> findOpenMaintenanceIdsForPickup(@Param("vehicleId") Integer vehicleId);

    // Mở phiếu bảo trì khi xe trả về hư hỏng hoặc pin dưới 80%; incidentId null khi chỉ do pin.
    @Modifying
    @Query(value = """
        insert into bao_tri_xe(MaXe, MaSuCo, LyDoBaoTri, NgayBatDau, TrangThaiBaoTri)
        values (:vehicleId, :incidentId, :reason, :startAt, '""" + VehicleMaintenance.PENDING + "')",
        nativeQuery = true)
    void openMaintenance(
            @Param("vehicleId") Integer vehicleId,
            @Param("incidentId") Integer incidentId,
            @Param("reason") String reason,
            @Param("startAt") LocalDateTime startAt
    );

    // Chỉ đọc mã xe, không nạp phiếu, để khóa xe trước rồi mới khóa phiếu.
    @Query("select m.vehicle.vehicleId from VehicleMaintenance m where m.maintenanceId = :id")
    Optional<Integer> findVehicleId(@Param("id") Integer id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from VehicleMaintenance m where m.maintenanceId = :id")
    Optional<VehicleMaintenance> findForUpdate(@Param("id") Integer id);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.vehicleModel", "vehicle.station", "confirmedBy"})
    Optional<VehicleMaintenance> findWithVehicleByMaintenanceId(Integer maintenanceId);

    @EntityGraph(attributePaths = {"vehicle", "vehicle.vehicleModel", "vehicle.station"})
    @Query("""
        select m from VehicleMaintenance m
        where (:openOnly = false or m.completedAt is null)
          and (:status is null or m.status = :status)
          and (:stationId is null or m.vehicle.station.stationId = :stationId)
          and (:fromAt is null or m.startedAt >= :fromAt)
          and (:toAt is null or m.startedAt < :toAt)
          and (:keyword is null
               or lower(m.vehicle.licensePlate) like :keyword
               or lower(m.vehicle.vehicleModel.modelName) like :keyword)
        order by case when m.completedAt is null then 0 else 1 end, m.startedAt desc, m.maintenanceId desc
        """)
    List<VehicleMaintenance> search(
            @Param("openOnly") boolean openOnly,
            @Param("status") String status,
            @Param("stationId") Integer stationId,
            @Param("fromAt") LocalDateTime fromAt,
            @Param("toAt") LocalDateTime toAt,
            @Param("keyword") String keyword
    );
}
