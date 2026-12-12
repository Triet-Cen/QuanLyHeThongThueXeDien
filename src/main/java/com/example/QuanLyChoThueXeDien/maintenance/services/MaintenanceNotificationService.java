package com.example.QuanLyChoThueXeDien.maintenance.services;

import com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository;
import com.example.QuanLyChoThueXeDien.license.repositories.LicenseVerifierRepository;
import com.example.QuanLyChoThueXeDien.rental.entities.BookingNotification;
import com.example.QuanLyChoThueXeDien.vehicle.entities.Vehicle;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;


@Service
@RequiredArgsConstructor
public class MaintenanceNotificationService {
    private final LicenseVerifierRepository staffProfiles;
    private final AccountRepository accounts;
    private final EntityManager em;

    public void notifyStationAndAdmins(Vehicle vehicle, Integer actorAccountId,
                                       String title, String content, LocalDateTime now) {
        Set<Integer> recipients = new LinkedHashSet<>(
                staffProfiles.findActiveStaffAccountIds(vehicle.getStation().getStationId()));
        recipients.addAll(accounts.findActiveAdminAccountIds());
        recipients.removeIf(id -> Objects.equals(id, actorAccountId));

        for (Integer accountId : recipients) {
            BookingNotification notification = new BookingNotification();
            notification.setAccountId(accountId);
            notification.setTitle(title);
            notification.setContent(content);
            notification.setSentAt(now);
            em.persist(notification);
        }
    }

    public static String describe(Vehicle vehicle) {
        return vehicle.getLicensePlate() + " (" + vehicle.getVehicleModel().getModelName()
                + ", " + vehicle.getStation().getStationName() + ")";
    }
}
