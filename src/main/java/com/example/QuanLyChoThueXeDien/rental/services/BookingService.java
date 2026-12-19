package com.example.QuanLyChoThueXeDien.rental.services;

import com.example.QuanLyChoThueXeDien.auth.entities.*;
import com.example.QuanLyChoThueXeDien.auth.repositories.*;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.repositories.DrivingLicenseRepository;
import com.example.QuanLyChoThueXeDien.maintenance.repositories.VehicleMaintenanceRepository;
import com.example.QuanLyChoThueXeDien.pricing.services.RentalQuoteService;
import com.example.QuanLyChoThueXeDien.rental.dtos.*;
import com.example.QuanLyChoThueXeDien.rental.entities.*;
import com.example.QuanLyChoThueXeDien.rental.repositories.*;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import com.example.QuanLyChoThueXeDien.vehicle.repositories.VehicleRepository;
import com.example.QuanLyChoThueXeDien.vehicle.service.VehicleStatusService;
import jakarta.persistence.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class BookingService {
    private final AccountRepository accounts;
    private final CustomerProfileRepository customers;
    private final DrivingLicenseRepository licenses;
    private final VehicleRepository vehicles;
    private final RentalRepository rentals;
    private final CouponRepository coupons;
    private final RentalQuoteService pricing;
    private final RentalClock clock;
    private final EntityManager em;
    private final VehicleStatusService vehicleStatuses;
    private final VehicleMaintenanceRepository maintenances;
    private final RentalRefundService refunds;

    @Transactional
    public BookingQuote quote(String email, BookingForm form) {
        requireCustomer(email, false);
        CustomerProfile customer = customers.findByAccount_Email(email)
            .orElseThrow(() -> new IllegalArgumentException("Chưa có hồ sơ khách hàng. Vui lòng hoàn thiện hồ sơ."));
        DrivingLicense license = licenses.findByCustomer_Account_Email(email).orElse(null);
        Vehicle vehicle = findVehicle(form);
        return calculate(form, vehicle, bookingEligibility(customer, license, form.getEndAt()),
            pickupLicenseError(license, form.getEndAt()) != null, false);
    }

    @Transactional
    public Integer create(String email, BookingQuote accepted) {
        if (accepted == null)
            throw new IllegalArgumentException("Phiên xác nhận không hợp lệ. Vui lòng xem lại báo giá.");
        Account account = requireCustomer(email, true);
        CustomerProfile customer = customers.findByAccount_Email(email)
            .orElseThrow(() -> new IllegalArgumentException("Vui lòng hoàn thiện hồ sơ."));
        em.refresh(customer, LockModeType.PESSIMISTIC_WRITE);
        BookingForm form = accepted.selection();
        DrivingLicense license = licenses.findByCustomer_Account_Email(email).orElse(null);
        if (license != null) em.refresh(license, LockModeType.PESSIMISTIC_WRITE);
        Vehicle vehicle = vehicles.findForUpdate(form.getVehicleId())
            .orElseThrow(() -> new IllegalArgumentException("Xe không còn tồn tại."));
        em.refresh(vehicle);
        String eligibility = bookingEligibility(customer, license, form.getEndAt());
        if (eligibility != null) throw new IllegalArgumentException(eligibility);
        // Customer -> license -> vehicle -> coupon -> existing rentals. All hold transitions use this order.
        BookingQuote current = calculate(form, vehicle, null, accepted.licenseCheckAtStation(), true);
        if (!accepted.samePrice(current))
            throw new IllegalArgumentException("Giá hoặc mã giảm đã thay đổi. Vui lòng xem và xác nhận báo giá mới.");
        boolean free = current.amounts().totalAmount().signum() == 0;
        LocalDateTime now = clock.now();
        validateTime(form, now);
        if (!rentals.conflicting(vehicle.getVehicleId(), form.getStartAt(), form.getEndAt(), now).isEmpty())
            throw new IllegalArgumentException("Xe đang được giữ chỗ chờ thanh toán hoặc đã được đặt trong khoảng giờ này. "
                + "Hai lượt thuê cùng xe phải cách nhau ít nhất 24 giờ để kiểm tra, sạc và bảo trì. Vui lòng chọn xe hoặc lịch khác.");
        Rental rental = new Rental();
        rental.setCustomer(customer); rental.setVehicle(vehicle); rental.setPickupStation(vehicle.getStation());
        rental.setStartAt(form.getStartAt()); rental.setEndAt(form.getEndAt());
        rental.setRentalDays(Math.toIntExact(current.duration().days())); rental.setExtraHours((int) current.duration().extraHours()); rental.setDailyRate(current.dailyRate());
        rental.setRentalAmount(current.amounts().rentalAmount()); rental.setDiscountAmount(current.amounts().discountAmount());
        rental.setTotalAmount(current.amounts().totalAmount()); rental.setCouponCode(normalizeCoupon(form.getCouponCode()));

        rental.setCreatedAt(now); rental.setHoldExpiresAt(now.plusMinutes(15)); rental.setStatus("PENDING_PAYMENT");
        //Nơi để sửa số phút giữ đơn xe
        rentals.saveAndFlush(rental);
        record(rental, null, account.getAccountId(), "BOOKING_CREATED", now);
        if (free) {
            // Đơn 0đ (mã giảm 100%, BR25) không qua VNPay: xác nhận ngay, không tạo giao dịch.
            if (rental.getCouponCode() != null) coupons.findForUpdate(rental.getCouponCode()).orElseThrow().consumeReservedUse();
            rental.setStatus("BOOKED");
            rentals.saveAndFlush(rental);
            record(rental, "PENDING_PAYMENT", account.getAccountId(), "FREE_BOOKING", now);
            vehicleStatuses.recalculateVehicleStatus(vehicle, null);
        }
        em.flush();
        return rental.getRentalId();
    }

    @Transactional
    public Rental view(String email, Integer id) {
        return transition(email, id, false);
    }

    @Transactional
    public void cancel(String email, Integer id) {
        transition(email, id, true);
    }

    @Transactional
    public void expire(Integer id) {
        transition(null, id, false);
    }

    /** Join the caller's IPN transaction and serialize with cancellation and timeout. */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.MANDATORY)
    public Rental lockForPaymentNotification(Integer id) {
        return lockRental(null,id);
    }

    @Transactional(readOnly = true)
    public Rental readOwned(String email, Integer id) {
        Account account = requireCustomer(email, false);
        return rentals.findById(id)
            .filter(r -> r.getCustomer().getAccount().getAccountId().equals(account.getAccountId()))
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public List<Rental> own(String email) {
        requireCustomer(email, false);
        CustomerProfile customer = customers.findByAccount_Email(email)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return rentals.findForCustomer(customer.getCustomerId());
    }

    private Rental lockRental(Account actor, Integer id) {
        // Read ownership before acquiring any lock; refresh under locks before deciding a transition.
        Rental rental = rentals.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        CustomerProfile customer = rental.getCustomer();
        if (actor != null && !customer.getAccount().getAccountId().equals(actor.getAccountId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        em.refresh(customer, LockModeType.PESSIMISTIC_WRITE);
        vehicles.findForUpdate(rental.getVehicle().getVehicleId()).orElseThrow();
        if (rental.getCouponCode() != null) coupons.findForUpdate(rental.getCouponCode());
        em.refresh(rental, LockModeType.PESSIMISTIC_WRITE);
        return rental;
    }

    private Rental transition(String email, Integer id, boolean cancel) {
        Account actor = email == null ? null : requireCustomer(email, true);
        Rental rental = lockRental(actor,id);
        LocalDateTime now = clock.now();
        boolean expired = rental.isPending() && !rental.hasActiveHold(now);
        if (expired || (cancel && rental.isPending())) {
            String previous = rental.getStatus();
            rental.setStatus("CANCELLED");
            record(rental, previous, expired || actor == null ? null : actor.getAccountId(),
                expired ? "PAYMENT_TIMEOUT" : "CUSTOMER_CANCELLED", now);
        } else if (cancel && "BOOKED".equalsIgnoreCase(rental.getStatus())) {
            boolean refundable = now.isBefore(rental.getStartAt().minusHours(4));
            cancelBooked(rental, actor, refundable ? "BR39" : "Hủy trong vòng 4 giờ trước giờ nhận – không hoàn tiền thuê", now);
        } else if (cancel && !"CANCELLED".equalsIgnoreCase(rental.getStatus())) {
            throw new IllegalArgumentException("Chỉ được hủy đơn đang chờ thanh toán.");
        }
        // Initialize display data inside the transaction; the template never needs another customer's data.
        rental.getVehicle().getVehicleModel().getModelName(); rental.getPickupStation().getStationName();
        return rental;
    }


    @Transactional
    public Optional<BigDecimal> cancelByCompany(String email, int id, String reason) {
        Account actor = accounts.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        em.refresh(actor, LockModeType.PESSIMISTIC_WRITE);
        if (!"ADMIN".equalsIgnoreCase(actor.getRole()) || !"ACTIVE".equalsIgnoreCase(actor.getStatus()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        Rental rental = lockRental(null, id);
        if ("CANCELLED".equalsIgnoreCase(rental.getStatus())) return Optional.empty();
        if (reason == null || reason.isBlank() || reason.strip().length() > 500)
            throw new IllegalArgumentException("Vui lòng nhập lý do hủy, tối đa 500 ký tự.");
        if (!"BOOKED".equalsIgnoreCase(rental.getStatus()))
            throw new IllegalArgumentException("Chỉ hủy được đơn Đã đặt và chưa bàn giao.");
        LocalDateTime now = clock.now();
        if (now.isBefore(rental.getStartAt()))
            throw new IllegalArgumentException("Chưa đến giờ nhận xe. Xe có thể được bảo trì xong trước giờ nhận.");

        String cause = companyCancelCause(rental);
        if (cause == null)
            throw new IllegalArgumentException("Xe vẫn giao được (không bảo trì, không bị đơn khác giữ). Không thể hủy do doanh nghiệp.");

        cancelBooked(rental, actor, "BR41 – Hủy do doanh nghiệp: " + cause + " – " + reason.strip(), now);
        Optional<BigDecimal> refund = refunds.createCompanyRefund(id, now);
        refund.ifPresent(amount -> {
            BookingNotification notification = new BookingNotification();
            notification.setAccountId(rental.getCustomer().getAccount().getAccountId());
            notification.setTitle("Hoàn tiền do doanh nghiệp hủy đơn");
            notification.setContent("Đơn #" + id + " được hoàn 100% tiền thuê đã thanh toán: "
                + amount.setScale(0, java.math.RoundingMode.HALF_UP).toPlainString() + " đ. Vui lòng mở chi tiết đơn để nhập tài khoản nhận hoàn.");
            notification.setSentAt(now);
            em.persist(notification);
        });
        return refund;
    }

    // Lý do xe không giao được; null nếu xe vẫn giao được. Gọi sau khi đã khóa xe và đơn.
    private String companyCancelCause(Rental rental) {
        Vehicle vehicle = rental.getVehicle();
        List<String> causes = new ArrayList<>();
        List<Integer> openMaintenance = maintenances.findOpenMaintenanceIdsForPickup(vehicle.getVehicleId());
        if (!openMaintenance.isEmpty())
            causes.add("xe đang bảo trì (phiếu BT" + openMaintenance.get(0) + ")");
        else if ("Maintenance".equalsIgnoreCase(vehicle.getVehicleStatus()))
            causes.add("xe đang bảo trì");
        if (rentals.findOtherPickupStatuses(vehicle.getVehicleId(), rental.getRentalId()).contains("RENTED"))
            causes.add("đơn trước của xe chưa trả (BR64)");
        if (causes.isEmpty()) return null;

        List<?> incidents = em.createNativeQuery(
            "SELECT MaSuCo FROM bao_cao_su_co WHERE MaDonThue=:id ORDER BY MaSuCo DESC LIMIT 1")
            .setParameter("id", rental.getRentalId()).getResultList();
        if (!incidents.isEmpty()) causes.add("sự cố lúc giao #" + incidents.get(0) + " (BR47)");
        return String.join("; ", causes);
    }

    private void cancelBooked(Rental rental, Account actor, String reason, LocalDateTime now) {
        int id = rental.getRentalId();
        if (!"BOOKED".equalsIgnoreCase(rental.getStatus()) || !em.createNativeQuery(
            "SELECT MaBBGiao FROM bien_ban_giao_xe WHERE MaDonThue=:id FOR UPDATE")
            .setParameter("id",id).getResultList().isEmpty())
            throw new IllegalArgumentException("Chỉ hủy được đơn Đã đặt và chưa bàn giao.");
        var sources = em.createNativeQuery("""
            SELECT g.MaGD,g.SoTien FROM giao_dich_thanh_toan g
            WHERE g.MaDonThue=:id AND g.TrangThaiGD IN ('SUCCESS','THÀNH CÔNG')
            AND g.LoaiThanhToan IN ('RENTAL','TIỀN THUÊ') FOR UPDATE
            """).setParameter("id",id).getResultList();
        if (!sources.isEmpty() || rental.getTotalAmount().signum() == 0) {
            if (rental.getCouponCode()!=null) coupons.findForUpdate(rental.getCouponCode()).orElseThrow().restoreReservedUse();
        } else {
            reason += " – Cần đối soát nguồn thanh toán lịch sử";
        }
        vehicleStatuses.recalculateVehicleStatus(rental.getVehicle(), id);
        rental.setStatus("CANCELLED");
        record(rental,"BOOKED",actor.getAccountId(),reason,now);
    }

    private BookingQuote calculate(BookingForm form, Vehicle vehicle, String eligibility, boolean licenseCheckAtStation, boolean locked) {
        LocalDateTime now = clock.now();
        validateTime(form, now);
        if (locked) {
            em.refresh(vehicle.getStation(), LockModeType.PESSIMISTIC_READ);
            em.refresh(vehicle.getVehicleModel(), LockModeType.PESSIMISTIC_READ);
            em.refresh(vehicle.getVehicleModel().getCategory(), LockModeType.PESSIMISTIC_READ);
        }
        validateVehicle(form, vehicle);
        BigDecimal percent = BigDecimal.ZERO;
        String code = normalizeCoupon(form.getCouponCode());
        if (code != null) {
            Coupon coupon = (locked ? coupons.findForUpdate(code) : coupons.findById(code))
                .orElseThrow(() -> new IllegalArgumentException("Mã giảm không tồn tại. Vui lòng đổi hoặc chủ động bỏ mã."));
            now = clock.now();
            validateCoupon(coupon, now);
            long held = locked ? rentals.activeCouponHolds(code, now).size() : activeCouponCount(code, now);
            if (coupon.getRemainingQuantity() <= held)
                throw new IllegalArgumentException("Mã giảm đã hết quyền sử dụng. Vui lòng đổi hoặc chủ động bỏ mã.");
            percent = coupon.getPercent();
        }
        if (!locked && vehicles.searchAvailable(form.getStationId(), form.getCategoryId(), form.getModelId(),
            form.getStartAt(), form.getEndAt(), now).stream().noneMatch(v -> v.getVehicleId().equals(vehicle.getVehicleId()))) {
            throw new IllegalArgumentException("Xe không còn phù hợp với lịch đã chọn. "
                + "Hai lượt thuê cùng xe phải cách nhau ít nhất 24 giờ để kiểm tra, sạc và bảo trì. Vui lòng tìm lại.");
        }
        if (locked && !rentals.overdueRentals(vehicle.getVehicleId(), now).isEmpty())
            throw new IllegalArgumentException("Xe đang quá hạn trả và chưa hoàn tất. Vui lòng chọn xe khác hoặc liên hệ trạm.");
        var duration = RentalQuoteService.rentalDuration(form.getStartAt(), form.getEndAt());
        if (duration.days() > Integer.MAX_VALUE) throw new IllegalArgumentException("Khoảng thuê vượt khả năng xử lý.");
        BigDecimal rate = pricing.dailyRate(vehicle.getVehicleModel().getModelId(), form.getStartAt().toLocalDate());
        var amounts = RentalQuoteService.amounts(rate, duration.totalHours(), percent);
        return new BookingQuote(form.copy(), vehicle.getLicensePlate(), vehicle.getVehicleModel().getModelName(), vehicle.getVehicleModel().getImageUrl(),
            vehicle.getVehicleModel().getDescription(), vehicle.getStation().getStationName(), duration, rate, percent, amounts, eligibility, licenseCheckAtStation, now);
    }

    private long activeCouponCount(String code, LocalDateTime now) { return rentals.countCouponHolds(code, now); }

    private Account requireCustomer(String email, boolean lock) {
        Account account = accounts.findByEmail(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (lock) em.refresh(account, LockModeType.PESSIMISTIC_WRITE);
        if (!"CUSTOMER".equalsIgnoreCase(account.getRole()) || !"ACTIVE".equalsIgnoreCase(account.getStatus()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản không được phép đặt xe.");
        return account;
    }

    private Vehicle findVehicle(BookingForm form) {
        if (form.getVehicleId() == null) throw new IllegalArgumentException("Vui lòng chọn xe từ kết quả tìm kiếm.");
        return vehicles.findByVehicleId(form.getVehicleId())
            .orElseThrow(() -> new IllegalArgumentException("Xe không tồn tại."));
    }

    public static void validateTime(BookingForm form, LocalDateTime now) {
        if (form.getStationId() == null || form.getStartAt() == null || form.getEndAt() == null)
            throw new IllegalArgumentException("Vui lòng chọn trạm và nhập đủ ngày giờ nhận, trả.");
        if (form.getStartAt().isBefore(now)) throw new IllegalArgumentException("Giờ nhận xe không được nằm trong quá khứ.");
        if (!form.getEndAt().isAfter(form.getStartAt())) throw new IllegalArgumentException("Giờ trả xe phải sau giờ nhận.");
        RentalQuoteService.rentalDuration(form.getStartAt(), form.getEndAt()); // chặn thuê dưới 6 giờ
        if (!form.isScheduleWithinOpeningHours()) throw new IllegalArgumentException(RentalHours.MESSAGE);
        if (form.getStartAt().getNano() % 1000 != 0 || form.getEndAt().getNano() % 1000 != 0)
            throw new IllegalArgumentException("Độ chính xác thời gian không hợp lệ. Vui lòng chọn lại ngày giờ.");
    }

    private void validateVehicle(BookingForm f, Vehicle v) {
        var model = v.getVehicleModel();
        if (!Objects.equals(v.getStation().getStationId(), f.getStationId())
            || !"ACTIVE".equalsIgnoreCase(v.getStation().getStationStatus())
            || !"ACTIVE".equalsIgnoreCase(model.getModelStatus())
            || !"ACTIVE".equalsIgnoreCase(model.getCategory().getCategoryStatus())
            || "MAINTENANCE".equalsIgnoreCase(v.getVehicleStatus())
            || (f.getModelId() != null && !f.getModelId().equals(model.getModelId()))
            || (f.getCategoryId() != null && !f.getCategoryId().equals(model.getCategory().getCategoryId())))
            throw new IllegalArgumentException("Xe không phù hợp với trạm, loại, mẫu hoặc đang bảo trì.");
    }

    // GPLX chưa xác minh vẫn đặt được, khách trình bản gốc tại trạm. Chỉ chặn khi biết chắc không giao được.
    public static String bookingEligibility(CustomerProfile customer, DrivingLicense license, LocalDateTime end) {
        if (customer.getPhone() == null || customer.getPhone().isBlank()) return "Vui lòng bổ sung số điện thoại trong hồ sơ.";
        if (license != null && DrivingLicense.VERIFIED.equals(license.getVerificationStatus()) && expiresBefore(license, end))
            return "GPLX đã xác minh của bạn hết hạn trước ngày trả xe. Vui lòng cập nhật GPLX mới.";
        return null;
    }

    // Luật giao xe dùng chung cho phiếu nhận xe và server.
    public static String pickupLicenseError(DrivingLicense license, LocalDateTime end) {
        if (license == null) return "Khách chưa khai GPLX. Vui lòng kiểm tra GPLX bản gốc và xác minh trước khi giao xe.";
        if (!"B".equals(license.getLicenseClass())) return "GPLX của khách không phải hạng B.";
        if (!DrivingLicense.VERIFIED.equals(license.getVerificationStatus()))
            return "GPLX của khách chưa được xác minh. Vui lòng kiểm tra GPLX bản gốc trước khi giao xe.";
        if (expiresBefore(license, end)) return "GPLX của khách hết hạn trước ngày trả xe.";
        return null;
    }

    private static boolean expiresBefore(DrivingLicense license, LocalDateTime end) {
        return end == null || license.getExpiryDate() == null || license.getExpiryDate().isBefore(end.toLocalDate());
    }

    public static void validateCoupon(Coupon coupon, LocalDateTime now) {
        if (!"ACTIVE".equalsIgnoreCase(coupon.getStatus()) || coupon.getStartsAt() == null || coupon.getEndsAt() == null
            || now.isBefore(coupon.getStartsAt()) || now.isAfter(coupon.getEndsAt())
            || coupon.getRemainingQuantity() == null || coupon.getRemainingQuantity() <= 0
            || coupon.getPercent() == null || coupon.getPercent().signum() < 0 || coupon.getPercent().compareTo(BigDecimal.valueOf(100)) > 0)
            throw new IllegalArgumentException("Mã giảm không còn hợp lệ. Vui lòng đổi hoặc chủ động bỏ mã.");
    }

    public static String normalizeCoupon(String code) {
        if (code == null || code.isBlank()) return null;
        if (code.trim().length() > 50) throw new IllegalArgumentException("Mã giảm tối đa 50 ký tự.");
        return code.trim();
    }

    private void record(Rental rental, String previous, Integer actor, String reason, LocalDateTime now) {
        RentalHistory history = new RentalHistory();
        history.setRental(rental); history.setPreviousStatus(previous); history.setNewStatus(rental.getStatus());
        history.setActorId(actor); history.setReason(reason); history.setChangedAt(now); em.persist(history);
        // Đơn 0đ chỉ báo một lần khi PENDING_PAYMENT -> BOOKED (FREE_BOOKING).
        if (previous == null && rental.getTotalAmount().signum() == 0) return;
        boolean booked = "BOOKED".equals(rental.getStatus());
        BookingNotification notification = new BookingNotification();
        notification.setAccountId(rental.getCustomer().getAccount().getAccountId());
        notification.setTitle(booked ? "Đặt xe thành công" : previous == null ? "Đã tạo đơn chờ thanh toán" : "Đơn thuê đã hủy");
        notification.setContent("Đơn #" + rental.getRentalId() + (booked ? ": đã xác nhận, không cần thanh toán."
            : previous == null ? ": vui lòng thanh toán trước " + rental.getHoldExpiresAt().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss dd/MM/yyyy"))
            : ("PAYMENT_TIMEOUT".equals(reason) ? ": đã hết hạn thanh toán." : ": đã hủy. " + reason)));
        notification.setSentAt(now); em.persist(notification);
    }
}
