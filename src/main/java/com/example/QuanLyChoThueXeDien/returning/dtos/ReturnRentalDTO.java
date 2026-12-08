package com.example.QuanLyChoThueXeDien.returning.dtos;

import com.example.QuanLyChoThueXeDien.rental.entities.HandoverReport;
import com.example.QuanLyChoThueXeDien.rental.entities.Rental;
import com.example.QuanLyChoThueXeDien.returning.entities.ReturningReport;
import com.example.QuanLyChoThueXeDien.payment.dtos.PaymentFee;
import com.example.QuanLyChoThueXeDien.returning.services.LateFeeCalculator;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Getter
@Builder
public class ReturnRentalDTO {
    // Thông tin đơn
    private Integer rentalId;
    private String customerName;
    private String email;
    private String phone;
    private String vehicleModel;
    private String licensePlate;
    private String stationName;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private BigDecimal dailyRate;
    private BigDecimal rentalAmount;
    private BigDecimal discountAmount;
    private BigDecimal totalAmount;
    private String status;
    private boolean received;
    private boolean overdue;

    // Biên bản giao xe, để đối chiếu
    private LocalDateTime handedOverAt;
    private BigDecimal handoverBattery;

    // Biên bản trả xe, có khi đã tiếp nhận
    private LocalDateTime returnedAt;
    private BigDecimal returnBattery;
    private String vehicleCondition;
    private String returnNotes;
    private boolean hasPhotos;

    // Phí trễ (xem trước / đã khóa)
    private long lateHours;
    private BigDecimal lateFee;

    // Phí phát sinh đã ghi nhận + khóa thu tiền mặt
    private List<PaymentFee> fees;
    private BigDecimal unpaidTotal;
    private String invoiceKey;

    // Đã có biên bản nhưng đơn còn RENTED: đang chờ đợt xử lý phát sinh.
    public boolean isWaitingForExtra() {
        return received && "RENTED".equals(status);
    }

    public static ReturnRentalDTO forList(Rental rental, boolean received, LocalDateTime now) {
        return base(rental, received, now).build();
    }

    // Chưa tiếp nhận: phí tạm tính theo giờ hiện tại. Đã tiếp nhận: phí theo giờ trả đã khóa trong biên bản.
    public static ReturnRentalDTO forDetail(Rental rental, HandoverReport handover,
                                            ReturningReport report, LocalDateTime now,
                                            List<PaymentFee> fees, BigDecimal unpaidTotal, String invoiceKey) {
        LocalDateTime feeBase = report != null ? report.getReturnedAt() : now;
        long lateHours = LateFeeCalculator.lateHours(rental.getEndAt(), feeBase);

        ReturnRentalDTOBuilder builder = base(rental, report != null, now)
                .lateHours(lateHours)
                .lateFee(LateFeeCalculator.lateFee(rental.getDailyRate(), lateHours))
                .fees(fees)
                .unpaidTotal(unpaidTotal)
                .invoiceKey(invoiceKey);

        if (handover != null) {
            builder.handedOverAt(handover.getHandedOverAt())
                    .handoverBattery(handover.getBatteryLevel());
        }

        if (report != null) {
            builder.returnedAt(report.getReturnedAt())
                    .returnBattery(report.getBatteryLevel())
                    .vehicleCondition(report.getVehicleCondition())
                    .returnNotes(report.getNotes())
                    .hasPhotos(report.getImageFolder() != null);
        }

        return builder.build();
    }

    // Phần chung cho cả danh sách và chi tiết.
    private static ReturnRentalDTOBuilder base(Rental rental, boolean received, LocalDateTime now) {
        var customer = rental.getCustomer();
        var vehicle = rental.getVehicle();

        return ReturnRentalDTO.builder()
                .rentalId(rental.getRentalId())
                .customerName(customer.getFullName())
                .email(customer.getAccount() != null ? customer.getAccount().getEmail() : null)
                .phone(customer.getPhone())
                .vehicleModel(vehicle.getVehicleModel().getModelName())
                .licensePlate(vehicle.getLicensePlate())
                .stationName(rental.getPickupStation().getStationName())
                .startAt(rental.getStartAt())
                .endAt(rental.getEndAt())
                .dailyRate(rental.getDailyRate())
                .rentalAmount(rental.getRentalAmount())
                .discountAmount(rental.getDiscountAmount())
                .totalAmount(rental.getTotalAmount())
                .status(rental.getStatus().toUpperCase(Locale.ROOT))
                .received(received)
                .overdue(!received && now.isAfter(rental.getEndAt()));
    }
}
