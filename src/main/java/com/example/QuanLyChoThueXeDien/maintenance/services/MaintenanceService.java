package com.example.QuanLyChoThueXeDien.maintenance.services;

import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceDetail;
import com.example.QuanLyChoThueXeDien.maintenance.dtos.MaintenanceFilter;
import com.example.QuanLyChoThueXeDien.maintenance.entities.VehicleMaintenance;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MaintenanceService {
    public static final BigDecimal MIN_BATTERY_TO_COMPLETE = new BigDecimal("80");
    private static final BigDecimal MAX_BATTERY = new BigDecimal("100");
    private static final int MAX_REASON_LENGTH = 1000;
    private static final Set<String> STATUSES = Set.of(
            VehicleMaintenance.PENDING, VehicleMaintenance.IN_PROGRESS, VehicleMaintenance.COMPLETED);

    private final VehicleMaintenanceRepository maintenances;
    private final VehicleRepository vehicles;
    private final RentalRepository rentals;
    private final AccountRepository accounts;
    private final LicenseVerifierRepository staffProfiles;
    private final VehicleStatusService vehicleStatuses;
    private final RentalClock clock;
    private final MaintenanceNotificationService notifications;

    // staff = null khi người thao tác là Admin (không giới hạn trạm).
    private record Actor(Account account, LicenseVerifier staff) {
        boolean isAdmin() {
            return staff == null;
        }

        String displayName() {
            return isAdmin() ? "Admin " + account.getEmail() : "Staff " + staff.getFullName();
        }
    }

    // ==================== XEM ====================

    @Transactional(readOnly = true)
    public List<VehicleMaintenance> list(String email, MaintenanceFilter filter) {
        Actor actor = requireActor(email);
        MaintenanceFilter f = filter == null ? MaintenanceFilter.openOnly() : filter;

        String status = f.status() == null || f.status().isBlank() ? null : f.status().strip().toUpperCase();
        boolean openOnly = MaintenanceFilter.OPEN.equals(status);
        if (openOnly) {
            status = null;
        } else if (status != null && !STATUSES.contains(status)) {
            throw new IllegalArgumentException("Trạng thái phiếu không hợp lệ.");
        }
        if (f.fromDate() != null && f.toDate() != null && f.fromDate().isAfter(f.toDate())) {
            throw new IllegalArgumentException("Ngày bắt đầu lọc phải trước hoặc bằng ngày kết thúc.");
        }

        Integer stationId = actor.isAdmin() ? f.stationId() : actor.staff().getStation().getStationId();
        String keyword = f.keyword() == null || f.keyword().isBlank()
                ? null : "%" + f.keyword().strip().toLowerCase() + "%";

        return maintenances.search(
                openOnly,
                status,
                stationId,
                f.fromDate() == null ? null : f.fromDate().atStartOfDay(),
                f.toDate() == null ? null : f.toDate().plusDays(1).atStartOfDay(),
                keyword
        );
    }

    @Transactional(readOnly = true)
    public MaintenanceDetail detail(String email, Integer id) {
        Actor actor = requireActor(email);
        VehicleMaintenance maintenance = maintenances.findWithVehicleByMaintenanceId(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        requireStation(actor, maintenance.getVehicle());
        return new MaintenanceDetail(
                maintenance, rentals.findBookedByVehicle(maintenance.getVehicle().getVehicleId()));
    }

    // ==================== MỞ PHIẾU TAY ====================

    @Transactional(readOnly = true)
    public List<Vehicle> openableVehicles(String email) {
        Actor actor = requireActor(email);
        Integer stationId = actor.isAdmin() ? null : actor.staff().getStation().getStationId();
        return vehicles.findOpenableForMaintenance(stationId);
    }

    // Xe Available/Booked mới được mở tay; xe Booked vẫn mở, đơn bị ảnh hưởng chỉ hiện cảnh báo.
    @Transactional
    public Integer open(String email, Integer vehicleId, String reason) {
        Actor actor = requireActor(email);
        String cleanReason = reason == null ? "" : reason.strip();
        if (cleanReason.isEmpty() || cleanReason.length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("Vui lòng nhập lý do bảo trì, tối đa " + MAX_REASON_LENGTH + " ký tự.");
        }

        Vehicle vehicle = vehicles.findForUpdate(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy xe."));
        requireStation(actor, vehicle);

        if (!maintenances.findOpenMaintenanceIdsForPickup(vehicleId).isEmpty()) {
            throw new IllegalArgumentException("Xe đã có phiếu bảo trì đang mở.");
        }
        List<String> rentalStatuses = rentals.findOtherPickupStatuses(vehicleId, null);
        if (rentalStatuses.contains("RENTED") || "Rented".equalsIgnoreCase(vehicle.getVehicleStatus())) {
            throw new IllegalArgumentException("Xe đang cho thuê, không thể mở phiếu bảo trì.");
        }
        boolean allowed = "Available".equalsIgnoreCase(vehicle.getVehicleStatus())
                || "Booked".equalsIgnoreCase(vehicle.getVehicleStatus());
        if (!allowed) {
            throw new IllegalArgumentException("Chỉ mở phiếu bảo trì cho xe đang sẵn sàng hoặc đã được đặt.");
        }

        LocalDateTime now = clock.now();
        VehicleMaintenance maintenance = new VehicleMaintenance();
        maintenance.setVehicle(vehicle);
        maintenance.setReason(cleanReason);
        maintenance.setStartedAt(now);
        maintenance.setStatus(VehicleMaintenance.PENDING);
        maintenances.save(maintenance);

        vehicle.setVehicleStatus("Maintenance");

        long booked = rentalStatuses.stream().filter("BOOKED"::equals).count();
        notifications.notifyStationAndAdmins(vehicle, actor.account().getAccountId(),
                "Mở phiếu bảo trì BT" + maintenance.getMaintenanceId(),
                "Xe " + MaintenanceNotificationService.describe(vehicle) + " vào bảo trì: " + cleanReason
                        + ". Người mở: " + actor.displayName() + "."
                        + (booked > 0 ? " Xe có " + booked + " đơn đã đặt bị ảnh hưởng." : ""),
                now);
        return maintenance.getMaintenanceId();
    }

    // ==================== BẮT ĐẦU XỬ LÝ ====================

    @Transactional
    public void start(String email, Integer id) {
        Actor actor = requireActor(email);
        VehicleMaintenance maintenance = lockMaintenance(id);
        requireStation(actor, maintenance.getVehicle());

        if (!VehicleMaintenance.PENDING.equals(maintenance.getStatus()) || maintenance.getCompletedAt() != null) {
            throw new IllegalArgumentException("Phiếu không ở trạng thái chờ xử lý. Vui lòng tải lại trang.");
        }
        maintenance.setStatus(VehicleMaintenance.IN_PROGRESS);
    }


    // ==================== HOÀN TẤT ====================

    @Transactional
    public void complete(String email, Integer id, BigDecimal battery) {
        Actor actor = requireActor(email);
        if (battery == null || battery.scale() > 2
                || battery.compareTo(MIN_BATTERY_TO_COMPLETE) < 0 || battery.compareTo(MAX_BATTERY) > 0) {
            throw new IllegalArgumentException("Mức pin sau bảo trì phải từ 80% đến 100%, tối đa 2 chữ số thập phân.");
        }

        VehicleMaintenance maintenance = lockMaintenance(id);
        Vehicle vehicle = maintenance.getVehicle();
        requireStation(actor, vehicle);

        // Kiểm tra lại sau khi khóa: request đóng thứ hai sẽ thấy phiếu đã hoàn tất.
        if (maintenance.getCompletedAt() != null) {
            throw new IllegalArgumentException("Phiếu bảo trì đã được hoàn tất. Vui lòng tải lại trang.");
        }
        if (!"Maintenance".equalsIgnoreCase(vehicle.getVehicleStatus())) {
            throw new IllegalArgumentException("Xe không ở trạng thái bảo trì.");
        }

        LocalDateTime now = clock.now();
        maintenance.setCompletedAt(now.isBefore(maintenance.getStartedAt()) ? maintenance.getStartedAt() : now);
        maintenance.setBatteryAfter(battery);
        maintenance.setConfirmedBy(actor.staff());
        maintenance.setStatus(VehicleMaintenance.COMPLETED);
        // Ghi xuống DB trước để truy vấn phiếu mở khi tính lại trạng thái xe không còn thấy phiếu này.
        maintenances.flush();

        vehicle.setBatteryLevel(battery);
        String vehicleStatus = vehicleStatuses.recalculateVehicleStatus(vehicle, null);

        notifications.notifyStationAndAdmins(vehicle, actor.account().getAccountId(),
                "Hoàn tất phiếu bảo trì BT" + maintenance.getMaintenanceId(),
                "Xe " + MaintenanceNotificationService.describe(vehicle) + " đã bảo trì xong, pin "
                        + battery.stripTrailingZeros().toPlainString() + "%, trạng thái xe: " + vehicleStatus
                        + ". Người xác nhận: " + actor.displayName() + ".",
                now);
    }

    // ==================== HỖ TRỢ ====================

    public static BigDecimal parseBattery(String value) {
        try {
            return new BigDecimal(value == null ? "" : value.strip());
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Vui lòng nhập mức pin sau bảo trì từ 80% đến 100%.");
        }
    }

    // Thứ tự khóa giống code hiện có: xe → phiếu.
    private VehicleMaintenance lockMaintenance(Integer id) {
        Integer vehicleId = maintenances.findVehicleId(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        vehicles.findForUpdate(vehicleId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return maintenances.findForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private Actor requireActor(String email) {
        Account account = accounts.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (!"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if ("ADMIN".equalsIgnoreCase(account.getRole())) {
            return new Actor(account, null);
        }
        if (!"STAFF".equalsIgnoreCase(account.getRole())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        LicenseVerifier staff = staffProfiles.findByAccount_Email(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (staff.getStation() == null) {
            throw new IllegalArgumentException("Tài khoản nhân viên chưa được phân công trạm.");
        }
        return new Actor(account, staff);
    }

    // Staff chỉ thao tác xe đang ở trạm mình; Admin không giới hạn.
    private void requireStation(Actor actor, Vehicle vehicle) {
        if (actor.isAdmin()) {
            return;
        }
        boolean sameStation = Objects.equals(
                actor.staff().getStation().getStationId(), vehicle.getStation().getStationId());
        if (!sameStation) {
            throw new IllegalArgumentException("Xe không thuộc trạm của bạn.");
        }
    }
}
