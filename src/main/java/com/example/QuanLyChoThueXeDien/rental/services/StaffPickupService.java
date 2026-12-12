package com.example.QuanLyChoThueXeDien.rental.services;

import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import com.example.QuanLyChoThueXeDien.Cloudinary.CloudinaryHandoverImages;
import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.license.repositories.DrivingLicenseRepository;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.payment.repositories.PaymentRepository;
import com.example.QuanLyChoThueXeDien.rental.dtos.PickupRentalDTO;
import com.example.QuanLyChoThueXeDien.rental.dtos.HandoverForm;
import com.example.QuanLyChoThueXeDien.rental.entities.HandoverReport;
import com.example.QuanLyChoThueXeDien.rental.entities.BookingNotification;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.rental.entities.RentalHistory;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceNotificationService;
import com.example.QuanLyChoThueXeDien.returning.repositories.ExtraFeeRepository;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class StaffPickupService {

    private final RentalRepository rentals;
    private final VehicleRepository vehicles;
    private final AccountRepository accounts;
    private final DrivingLicenseRepository licenses;
    private final PaymentRepository payments;
    private final RentalClock clock;
    private final EntityManager em;
    private final CloudinaryHandoverImages handoverImages;
    private final LicenseVerifierRepository staffProfiles;
    private final VehicleMaintenanceRepository maintenances;
    private final VehicleStatusService vehicleStatuses;
    private final ExtraFeeRepository incidents;
    private final MaintenanceNotificationService maintenanceNotifications;

    // danh sách đơn và lọc đơn

    @Transactional(readOnly = true)
    public List<PickupRentalDTO> search(
            String staffEmail,
            String query,
            LocalDate pickupDate
    ) {
        requireStaff(staffEmail);

        String keyword = query == null ? "" : query.strip();
        Integer searchedId = parseSearchId(keyword);

        LocalDateTime fromAt = null;
        LocalDateTime toAt = null;

        if (pickupDate != null) {
            if (pickupDate.getYear() < 1000
                    || pickupDate.getYear() >= 9999) {
                throw new IllegalArgumentException("Ngày nhận xe không hợp lệ.");
            }

            fromAt = pickupDate.atStartOfDay();
            toAt = pickupDate.plusDays(1).atStartOfDay();
        }

        List<Rental> results = rentals.searchPickup(
                keyword, searchedId, fromAt, toAt
        );

        return results.stream()
                .map(PickupRentalDTO::from)
                .toList();
    }

    // View detail của đơn

    @Transactional(readOnly = true)
    public PickupRentalDTO detail(String staffEmail, Integer rentalId) {
        requireStaff(staffEmail);

        Rental rental = rentals.findPickupDetail(rentalId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy đơn thuê."));

        return PickupRentalDTO.from(rental);
    }

    // Hàm xác nhận giao xe

    @Transactional
    public void confirm(String staffEmail, Integer rentalId, List<MultipartFile> images, HandoverForm form) {
        Account staff = requireStaff(staffEmail);
        form.validate();
        LicenseVerifier deliveringStaff = staffProfiles.findByAccount_Email(staffEmail)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản chưa có hồ sơ nhân viên."));
        LockedPickup pickup = lockPickup(rentalId);

        Rental rental = pickup.rental();
        LocalDateTime now = clock.now();

        requireWaitingForPickup(rental);
        validateConfirm(pickup, now);

        var uploadedIds = handoverImages.uploadImages(rental.getRentalId(), images);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    handoverImages.deleteImages(uploadedIds);
                }
            }
        });

        saveHandoverReport(rental, deliveringStaff, form, now);
        rental.setStatus("RENTED");
        rental.getVehicle().setVehicleStatus("Rented");

        saveHistory(rental, staff, "STAFF_PICKUP_CONFIRMED", now);
        notifyCustomer(rental, "Đã giao xe", now);

        em.flush();
    }

    private void saveHandoverReport(Rental rental, LicenseVerifier staff, HandoverForm form, LocalDateTime now) {
        HandoverReport report = new HandoverReport();
        report.setRental(rental);
        report.setStaff(staff);
        report.setHandedOverAt(now);
        report.setBatteryLevel(form.getBatteryLevel());
        report.setInteriorCondition(form.getInteriorCondition().strip());
        report.setExteriorCondition(form.getExteriorCondition().strip());
        report.setNotes(form.getNotes() == null ? null : form.getNotes().strip());
        report.setImageFolder(CloudinaryHandoverImages.folderForRental(rental.getRentalId()));
        em.persist(report);
    }

    // Hàm chuyển đơn thành no show

    @Transactional
    public void markNoShow(String staffEmail, Integer rentalId) {
        Account staff = requireStaff(staffEmail);
        LockedPickup pickup = lockPickup(rentalId);

        Rental rental = pickup.rental();
        LocalDateTime now = clock.now();

        requireWaitingForPickup(rental);
        vehicleStatuses.recalculateVehicleStatus(rental.getVehicle(), rental.getRentalId());

        rental.setStatus("NO_SHOW");

        saveHistory(rental, staff, "STAFF_NO_SHOW", now);
        notifyCustomer(rental, "Ghi nhận không đến nhận xe", now);

        em.flush();
    }

    // BR47: xe không đạt lúc giao → ghi sự cố, mở phiếu bảo trì; đơn giữ BOOKED để Admin hủy do doanh nghiệp.
    @Transactional
    public void reportVehicleFailure(String staffEmail, Integer rentalId, String description, String severity) {
        Account staff = requireStaff(staffEmail);
        String cleanDescription = description == null ? "" : description.strip();
        if (cleanDescription.isEmpty() || cleanDescription.length() > 4000) {
            throw new IllegalArgumentException("Vui lòng mô tả tình trạng xe không đạt, tối đa 4000 ký tự.");
        }
        if (!Set.of("LOW", "MEDIUM", "HIGH").contains(severity)) {
            throw new IllegalArgumentException("Vui lòng chọn mức độ sự cố.");
        }
        LicenseVerifier reporter = staffProfiles.findByAccount_Email(staffEmail)
                .orElseThrow(() -> new IllegalArgumentException("Tài khoản chưa có hồ sơ nhân viên."));

        LockedPickup pickup = lockPickup(rentalId);
        Rental rental = pickup.rental();
        Vehicle vehicle = rental.getVehicle();
        LocalDateTime now = clock.now();

        requireWaitingForPickup(rental);
        if (reporter.getStation() == null || !Objects.equals(
                reporter.getStation().getStationId(), rental.getPickupStation().getStationId())) {
            throw new IllegalArgumentException("Đơn không thuộc trạm của bạn.");
        }

        int incidentId = incidents.insertIncident(vehicle.getVehicleId(), rental.getRentalId(),
                reporter.getStaffId(), now, cleanDescription, severity, null);
        String reason = "Xe không đạt khi giao đơn #" + rental.getRentalId() + ": " + cleanDescription;
        if (maintenances.findOpenMaintenanceIdsForPickup(vehicle.getVehicleId()).isEmpty()) {
            maintenances.openMaintenance(vehicle.getVehicleId(), incidentId, reason, now);
        }
        vehicleStatuses.recalculateVehicleStatus(vehicle, null);

        saveHistory(rental, staff, "STAFF_PICKUP_FAILED – sự cố #" + incidentId, now);
        maintenanceNotifications.notifyStationAndAdmins(vehicle, staff.getAccountId(),
                "Xe không đạt khi giao đơn #" + rental.getRentalId(),
                "Xe " + MaintenanceNotificationService.describe(vehicle) + " vào bảo trì: " + reason
                        + ". Người ghi nhận: Staff " + reporter.getFullName()
                        + ". Admin xem xét hủy đơn do doanh nghiệp và hoàn 100% tiền thuê.",
                now);

        em.flush();
    }

    // ==================== KIỂM TRA QUYỀN ====================

    private Account requireStaff(String email) {
        Account account = accounts.findByEmail(email)
                .orElseThrow(() ->
                        new ResponseStatusException(HttpStatus.FORBIDDEN));

        boolean isStaff = "STAFF".equalsIgnoreCase(account.getRole());
        boolean isActive = "ACTIVE".equalsIgnoreCase(account.getStatus());

        if (!isStaff || !isActive) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }

        return account;
    }

    // Từ khóa có thể là tên/email/điện thoại, không bắt buộc là mã đơn.
    private Integer parseSearchId(String keyword) {
        try {
            int id = Integer.parseInt(keyword);
            return id > 0 ? id : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    // ==================== KHÓA DỮ LIỆU ====================

    private LockedPickup lockPickup(Integer rentalId) {
        if (rentalId == null || rentalId <= 0) {
            throw new IllegalArgumentException("Mã đơn thuê không hợp lệ.");
        }

        Rental rental = rentals.findById(rentalId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy đơn thuê."));

        var customer = rental.getCustomer();
        Integer customerId = customer.getCustomerId();
        Integer vehicleId = rental.getVehicle().getVehicleId();

        // Giữ cùng thứ tự với luồng đặt xe:
        // khách hàng -> GPLX -> xe -> đơn.
        em.refresh(customer, LockModeType.PESSIMISTIC_WRITE);

        DrivingLicense license = licenses
                .findByCustomer_Account_Email(customer.getAccount().getEmail())
                .orElse(null);

        if (license != null) {
            em.refresh(license, LockModeType.PESSIMISTIC_WRITE);
        }

        Vehicle vehicle = vehicles.findForUpdate(vehicleId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Không tìm thấy xe."));

        em.refresh(vehicle, LockModeType.PESSIMISTIC_WRITE);
        em.refresh(rental, LockModeType.PESSIMISTIC_WRITE);

        boolean sameCustomer = Objects.equals(
                customerId, rental.getCustomer().getCustomerId()
        );

        boolean sameVehicle = Objects.equals(
                vehicleId, rental.getVehicle().getVehicleId()
        );

        if (!sameCustomer || !sameVehicle) {
            throw new IllegalArgumentException(
                    "Khách hoặc xe của đơn đã thay đổi. Vui lòng tải lại."
            );
        }

        return new LockedPickup(rental, license);
    }

    // ==================== ĐIỀU KIỆN CHUNG ====================

    private void requireWaitingForPickup(Rental rental) {
        if (!"BOOKED".equalsIgnoreCase(rental.getStatus())) {
            throw new IllegalArgumentException(
                    "Đơn không còn chờ nhận xe. Vui lòng tải lại."
            );
        }

        boolean alreadyHandedOver = !rentals
                .findPickupHandoverIds(rental.getRentalId())
                .isEmpty();

        if (alreadyHandedOver) {
            throw new IllegalArgumentException("Đơn đã có biên bản giao xe.");
        }
    }

    // ==================== ĐIỀU KIỆN GIAO XE ====================

    private void validateConfirm(LockedPickup pickup, LocalDateTime now) {
        Rental rental = pickup.rental();
        Vehicle vehicle = rental.getVehicle();

        if (!payments.isRentalPaid(rental.getRentalId())) {
            throw new IllegalArgumentException(
                    "Đơn chưa thanh toán tiền thuê thành công."
            );
        }

        if (rental.getStartAt() == null || rental.getEndAt() == null
                || !rental.getEndAt().isAfter(rental.getStartAt())) {
            throw new IllegalArgumentException("Thời gian thuê không hợp lệ.");
        }

        /*if (now.isBefore(rental.getStartAt())) {
            throw new IllegalArgumentException("Chưa đến thời điểm nhận xe.");
        }*/

        if (!now.isBefore(rental.getEndAt())) {
            throw new IllegalArgumentException("Đã hết thời gian thuê.");
        }

        String licenseError = BookingService.eligibility(
                rental.getCustomer(),
                pickup.license(),
                rental.getEndAt()
        );

        if (licenseError != null) {
            throw new IllegalArgumentException(licenseError);
        }

        boolean correctStation = Objects.equals(
                vehicle.getStation().getStationId(),
                rental.getPickupStation().getStationId()
        );

        if (!correctStation) {
            throw new IllegalArgumentException("Xe không ở đúng trạm nhận.");
        }

        boolean maintenance = !maintenances
                .findOpenMaintenanceIdsForPickup(vehicle.getVehicleId())
                .isEmpty();

        if (maintenance
                || "Maintenance".equalsIgnoreCase(vehicle.getVehicleStatus())) {
            throw new IllegalArgumentException("Xe đang bảo trì.");
        }

        List<String> otherStatuses = rentals.findOtherPickupStatuses(
                vehicle.getVehicleId(), rental.getRentalId()
        );

        if (otherStatuses.contains("RENTED")
                || "Rented".equalsIgnoreCase(vehicle.getVehicleStatus())) {
            throw new IllegalArgumentException(
                    "Xe đang phục vụ lượt thuê khác."
            );
        }

        boolean ready = "Booked".equalsIgnoreCase(vehicle.getVehicleStatus())
                || "Available".equalsIgnoreCase(vehicle.getVehicleStatus());

        if (!ready) {
            throw new IllegalArgumentException(
                    "Trạng thái xe chưa phù hợp để bàn giao."
            );
        }
    }

    // ==================== LỊCH SỬ ====================

    private void saveHistory(
            Rental rental,
            Account staff,
            String reason,
            LocalDateTime now
    ) {
        RentalHistory history = new RentalHistory();

        history.setRental(rental);
        history.setPreviousStatus("BOOKED");
        history.setNewStatus(rental.getStatus());
        history.setActorId(staff.getAccountId());
        history.setChangedAt(now);
        history.setReason(reason);

        em.persist(history);
    }

    // ==================== THÔNG BÁO CHO KHÁCH ====================

    private void notifyCustomer(
            Rental rental,
            String title,
            LocalDateTime now
    ) {
        BookingNotification notification = new BookingNotification();

        notification.setAccountId(
                rental.getCustomer().getAccount().getAccountId()
        );
        notification.setTitle(title);
        notification.setContent(
                "Đơn #" + rental.getRentalId() + ": " + rental.getStatus()
        );
        notification.setSentAt(now);

        em.persist(notification);
    }

    // Gom dữ liệu đã khóa cho một lần thao tác, không lưu vào field của service.
    private record LockedPickup(Rental rental, DrivingLicense license) {
    }
}
