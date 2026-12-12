package com.example.QuanLyChoThueXeDien.returning.services;

import com.example.QuanLyChoThueXeDien.Cloudinary.CloudinaryReturningImages;
import com.example.QuanLyChoThueXeDien.auth.entities.Account;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.payment.dtos.PaymentFee;
import com.example.QuanLyChoThueXeDien.payment.services.PaymentService;
import com.example.QuanLyChoThueXeDien.returning.repositories.ExtraFeeRepository;
import com.example.QuanLyChoThueXeDien.rental.entities.BookingNotification;
import com.example.QuanLyChoThueXeDien.rental.entities.HandoverReport;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.rental.entities.RentalHistory;
import com.example.QuanLyChoThueXeDien.rental.repositories.RentalRepository;
import com.example.QuanLyChoThueXeDien.rental.services.RentalClock;
import com.example.QuanLyChoThueXeDien.returning.dtos.ReturnForm;
import com.example.QuanLyChoThueXeDien.returning.dtos.ReturnRentalDTO;
import com.example.QuanLyChoThueXeDien.returning.entities.ReturningReport;
import com.example.QuanLyChoThueXeDien.returning.repositories.ReturningReportRepository;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.maintenance.services.MaintenanceNotificationService;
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

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class StaffReturnService {
    private static final BigDecimal MIN_BATTERY_TO_RENT = new BigDecimal("80");

    private final RentalRepository rentals;
    private final VehicleRepository vehicles;
    private final ReturningReportRepository returnReports;
    private final LicenseVerifierRepository staffProfiles;
    private final CloudinaryReturningImages images;
    private final ExtraFeeRepository extraFees;
    private final PaymentService paymentService;
    private final RentalClock clock;
    private final EntityManager em;
    private final VehicleMaintenanceRepository maintenances;
    private final VehicleStatusService vehicleStatuses;
    private final MaintenanceNotificationService maintenanceNotifications;

    // ==================== DANH SÁCH ====================

    @Transactional(readOnly = true)
    public List<ReturnRentalDTO> search(String staffEmail, String query) {
        LicenseVerifier staff = requireStaff(staffEmail);
        String keyword = query == null ? "" : query.strip();

        List<Rental> results = rentals.searchReturns(
                staff.getStation().getStationId(), keyword, parseSearchId(keyword));
        if (results.isEmpty()) {
            return List.of();
        }

        List<Integer> rentalIds = new ArrayList<>();
        for (Rental rental : results) {
            rentalIds.add(rental.getRentalId());
        }
        List<Integer> receivedIds = returnReports.findReceivedRentalIds(rentalIds);

        LocalDateTime now = clock.now();
        List<ReturnRentalDTO> items = new ArrayList<>();
        for (Rental rental : results) {
            items.add(ReturnRentalDTO.forList(rental, receivedIds.contains(rental.getRentalId()), now));
        }
        return items;
    }

    // ==================== CHI TIẾT ====================

    @Transactional(readOnly = true)
    public ReturnRentalDTO detail(String staffEmail, Integer rentalId) {
        LicenseVerifier staff = requireStaff(staffEmail);
        Rental rental = rentals.findPickupDetail(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuê."));
        requireSameStation(staff, rental);

        ReturningReport report = returnReports.findByRental_RentalId(rentalId).orElse(null);
        // Đã có biên bản thì luôn mở lại được (kể cả đã COMPLETED); chưa có thì phải đang thuê.
        if (report == null && !"RENTED".equalsIgnoreCase(rental.getStatus())) {
            throw new IllegalArgumentException("Đơn không ở trạng thái đang thuê.");
        }

        HandoverReport handover = rentals.findHandover(rentalId).orElse(null);

        List<PaymentFee> fees = extraFees.findByRental(rentalId);
        BigDecimal unpaidTotal = fees.stream().filter(PaymentFee::unpaid)
                .map(PaymentFee::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        // Khóa phí để form tiền mặt gửi lại; tính từ fees đã đọc, không khóa DB (detail read-only).
        String invoiceKey = (report != null && "RENTED".equalsIgnoreCase(rental.getStatus())
                && unpaidTotal.signum() > 0) ? PaymentService.feeInvoiceKey(rentalId, fees) : null;

        return ReturnRentalDTO.forDetail(rental, handover, report, clock.now(),
                fees, unpaidTotal, invoiceKey);
    }

    // ==================== TIẾP NHẬN TRẢ XE ====================

    /** Trả về true nếu đơn đã hoàn tất; false nếu đã lưu biên bản nhưng còn phát sinh chờ xử lý. */
    @Transactional
    public boolean receive(String staffEmail, Integer rentalId, ReturnForm form, List<MultipartFile> files) {
        LicenseVerifier staff = requireStaff(staffEmail);
        form.validate();

        Rental rental = lockRental(rentalId);
        requireSameStation(staff, rental);
        requireWaitingForReturn(rental);

        HandoverReport handover = rentals.findHandover(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Đơn chưa có biên bản giao xe."));
        LocalDateTime now = clock.now();
        LocalDateTime returnedAt = form.getReturnedAt();
        if (returnedAt.isAfter(now)) {
            throw new IllegalArgumentException("Giờ trả không được ở tương lai.");
        }
        if (returnedAt.isBefore(handover.getHandedOverAt())) {
            throw new IllegalArgumentException("Giờ trả không được trước giờ giao xe.");
        }

        String imageFolder = uploadReturnImages(rentalId, files, form.isConfirmNoPhoto());
        ReturningReport report = saveReport(rental, staff, form, returnedAt, imageFolder);

        // Xe hư hỏng: lập sự cố để gắn vào phí hư hỏng và phiếu bảo trì.
        Integer incidentId = null;
        if (form.isDamaged()) {
            incidentId = extraFees.insertIncident(rental.getVehicle().getVehicleId(), rentalId,
                    staff.getStaffId(), returnedAt, form.getNotes().strip(),
                    form.getDamageSeverity(), imageFolder);
        }

        // Phí trễ tính theo giờ trả Staff ghi nhận, không theo lúc bấm nút.
        long lateHours = LateFeeCalculator.lateHours(rental.getEndAt(), returnedAt);
        BigDecimal lateFee = LateFeeCalculator.lateFee(rental.getDailyRate(), lateHours);
        BigDecimal damageFee = form.roundedDamageFee();

        if (lateFee.signum() > 0) {
            extraFees.insertFee(rentalId, null, "LATE_FEE", lateFee,
                    "Trả trễ " + lateHours + " giờ × " + rental.getDailyRate().toPlainString() + "đ/ngày ÷ 24", now);
        }
        if (damageFee.signum() > 0) {
            extraFees.insertFee(rentalId, incidentId, "DAMAGE_FEE", damageFee, form.getNotes().strip(), now);
        }

        // BR58: không có khoản phải thu thì hoàn tất ngay (kể cả xe hư hỏng phí 0đ).
        if (lateFee.signum() == 0 && damageFee.signum() == 0) {
            complete(rental, report, staff, now);
            em.flush();
            return true;
        }

        notify(rental, "Có phí phát sinh",
                "Đơn #" + rentalId + " có phí " + lateFee.add(damageFee).toPlainString()
                + "đ. Vui lòng thanh toán VNPay trong Đơn của tôi hoặc trả tiền mặt tại trạm.", now);
        em.flush();
        return false;
    }

    // ==================== THU TIỀN MẶT ====================

    /** Staff xác nhận đã nhận đủ tiền mặt; trả về số tiền đã thu. */
    @Transactional
    public BigDecimal collectCash(String staffEmail, Integer rentalId, String invoiceKey) {
        LicenseVerifier staff = requireStaff(staffEmail);
        Rental rental = rentals.findById(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuê."));
        requireSameStation(staff, rental);
        // Không khóa ở đây: PaymentService khóa theo đúng thứ tự của IPN.
        return paymentService.recordCashFee(rentalId, invoiceKey, staff.getAccount().getAccountId());
    }

    // ==================== HOÀN TẤT TRẢ XE ====================

    @Transactional
    public void completeReturn(String staffEmail, Integer rentalId) {
        LicenseVerifier staff = requireStaff(staffEmail);
        Rental rental = lockRental(rentalId);
        requireSameStation(staff, rental);
        if (!"RENTED".equalsIgnoreCase(rental.getStatus())) {
            throw new IllegalArgumentException("Đơn không ở trạng thái đang thuê.");
        }
        ReturningReport report = returnReports.findByRental_RentalId(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Đơn chưa được tiếp nhận trả xe."));
        if (extraFees.hasUnpaid(rentalId)) {
            throw new IllegalArgumentException("Đơn còn phí phát sinh chưa thanh toán.");
        }
        complete(rental, report, staff, clock.now());
        em.flush();
    }

    // ==================== KIỂM TRA ====================

    private LicenseVerifier requireStaff(String email) {
        LicenseVerifier staff = staffProfiles.findByAccount_Email(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        Account account = staff.getAccount();
        if (!"STAFF".equalsIgnoreCase(account.getRole()) || !"ACTIVE".equalsIgnoreCase(account.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        }
        if (staff.getStation() == null) {
            throw new IllegalArgumentException("Tài khoản nhân viên chưa được phân công trạm.");
        }
        return staff;
    }

    // Xe được trả về đúng trạm đã nhận, nên chỉ Staff của trạm đó được tiếp nhận.
    private void requireSameStation(LicenseVerifier staff, Rental rental) {
        boolean sameStation = Objects.equals(
                staff.getStation().getStationId(), rental.getPickupStation().getStationId());
        if (!sameStation) {
            throw new IllegalArgumentException("Đơn không thuộc trạm của bạn.");
        }
    }

    private void requireWaitingForReturn(Rental rental) {
        if (!"RENTED".equalsIgnoreCase(rental.getStatus())) {
            throw new IllegalArgumentException("Đơn không ở trạng thái đang thuê.");
        }
        if (returnReports.findByRental_RentalId(rental.getRentalId()).isPresent()) {
            throw new IllegalArgumentException("Đơn đã được tiếp nhận trả xe. Vui lòng tải lại để xem biên bản.");
        }
    }

    // ==================== KHÓA DỮ LIỆU ====================

    //cái này chống 2 nhân viên của trạm bấm cùng lúc
    private Rental lockRental(Integer rentalId) {
        if (rentalId == null || rentalId <= 0) {
            throw new IllegalArgumentException("Mã đơn thuê không hợp lệ.");
        }
        Rental rental = rentals.findById(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn thuê."));
        Integer vehicleId = rental.getVehicle().getVehicleId();

        // Cùng thứ tự với giao xe: khóa xe trước rồi tới đơn, tránh deadlock.
        Vehicle vehicle = vehicles.findForUpdate(vehicleId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy xe."));
        em.refresh(vehicle, LockModeType.PESSIMISTIC_WRITE);
        em.refresh(rental, LockModeType.PESSIMISTIC_WRITE);

        if (!Objects.equals(vehicleId, rental.getVehicle().getVehicleId())) {
            throw new IllegalArgumentException("Xe của đơn đã thay đổi. Vui lòng tải lại.");
        }
        return rental;
    }

    // ==================== ẢNH VÀ BIÊN BẢN ====================

    // Q2: không ảnh thì phải có xác nhận của Staff; khi đó lưu NULL, không dùng URL giả.
    private String uploadReturnImages(Integer rentalId, List<MultipartFile> files, boolean confirmNoPhoto) {
        List<String> uploadedIds = images.uploadImages(rentalId, files);
        if (uploadedIds.isEmpty()) {
            if (!confirmNoPhoto) {
                throw new IllegalArgumentException(
                        "Ảnh trả xe hiện chưa có. Hãy thêm ảnh hoặc xác nhận tiếp nhận không ảnh.");
            }
            return null;
        }

        // Lưu DB lỗi thì dọn ảnh vừa upload, giống luồng giao xe.
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    images.deleteImages(uploadedIds);
                }
            }
        });
        return CloudinaryReturningImages.folderForRental(rentalId);
    }

    private ReturningReport saveReport(Rental rental, LicenseVerifier staff, ReturnForm form,
                                       LocalDateTime returnedAt, String imageFolder) {
        ReturningReport report = new ReturningReport();
        report.setRental(rental);
        report.setStaff(staff);
        report.setReturnedAt(returnedAt);
        report.setBatteryLevel(form.getBatteryLevel());
        report.setVehicleCondition(form.getVehicleCondition());
        report.setNotes(form.getNotes() == null || form.getNotes().isBlank() ? null : form.getNotes().strip());
        report.setImageFolder(imageFolder);
        em.persist(report);
        return report;
    }

    // ==================== HOÀN TẤT ====================

    private void complete(Rental rental, ReturningReport report, LicenseVerifier staff, LocalDateTime now) {
        Vehicle vehicle = rental.getVehicle();
        rental.setStatus("COMPLETED");
        vehicle.setBatteryLevel(report.getBatteryLevel());
        vehicle.setVehicleStatus(nextVehicleStatus(rental, report, now));

        saveHistory(rental, staff, now);
        notify(rental, "Đã trả xe", "Đơn #" + rental.getRentalId() + " đã hoàn tất.", now);
    }

    // Xe hư hỏng hoặc pin < 80% → Maintenance (gắn sự cố nếu có); còn lại Booked/Available.
    private String nextVehicleStatus(Rental rental, ReturningReport report, LocalDateTime now) {
        Integer vehicleId = rental.getVehicle().getVehicleId();

        boolean damaged = ReturningReport.DAMAGED.equals(report.getVehicleCondition());
        boolean lowBattery = report.getBatteryLevel().compareTo(MIN_BATTERY_TO_RENT) < 0;
        if (damaged || lowBattery) {
            if (maintenances.findOpenMaintenanceIdsForPickup(vehicleId).isEmpty()) {
                String battery = report.getBatteryLevel().stripTrailingZeros().toPlainString();
                String reason = !damaged ? "Pin dưới 80% khi trả xe đơn #" + rental.getRentalId()
                        : lowBattery ? "Hư hỏng khi trả xe đơn #" + rental.getRentalId() + "; pin " + battery + "%"
                        : "Hư hỏng khi trả xe đơn #" + rental.getRentalId();
                maintenances.openMaintenance(vehicleId,
                        extraFees.findIncidentId(rental.getRentalId()).orElse(null), reason, now);
                maintenanceNotifications.notifyStationAndAdmins(rental.getVehicle(),
                        report.getStaff().getAccount().getAccountId(),
                        "Mở phiếu bảo trì khi trả xe",
                        "Xe " + MaintenanceNotificationService.describe(rental.getVehicle()) + " vào bảo trì: "
                                + reason + ". Người tiếp nhận: Staff " + report.getStaff().getFullName() + ".",
                        now);
            }
            return "Maintenance";
        }

        return vehicleStatuses.recalculateVehicleStatus(rental.getVehicle(), rental.getRentalId());
    }

    private void saveHistory(Rental rental, LicenseVerifier staff, LocalDateTime now) {
        RentalHistory history = new RentalHistory();
        history.setRental(rental);
        history.setPreviousStatus("RENTED");
        history.setNewStatus("COMPLETED");
        history.setActorId(staff.getAccount().getAccountId());
        history.setChangedAt(now);
        history.setReason("STAFF_RETURN_COMPLETED");
        em.persist(history);
    }

    private void notify(Rental rental, String title, String content, LocalDateTime now) {
        BookingNotification notification = new BookingNotification();
        notification.setAccountId(rental.getCustomer().getAccount().getAccountId());
        notification.setTitle(title);
        notification.setContent(content);
        notification.setSentAt(now);
        em.persist(notification);
    }

    // Từ khóa có thể là biển số/tên/điện thoại, không bắt buộc là mã đơn.
    private Integer parseSearchId(String keyword) {
        try {
            int id = Integer.parseInt(keyword);
            return id > 0 ? id : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
