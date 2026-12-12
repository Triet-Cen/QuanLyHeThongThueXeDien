package com.example.QuanLyChoThueXeDien.license.repositories;
import com.example.QuanLyChoThueXeDien.license.entities.LicenseVerifier;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;
public interface LicenseVerifierRepository extends JpaRepository<LicenseVerifier, Integer> {
    Optional<LicenseVerifier> findByAccount_Email(String email);

    @Query("""
        select s.account.accountId from LicenseVerifier s
        where s.station.stationId = :stationId
          and upper(s.account.role) = 'STAFF' and upper(s.account.status) = 'ACTIVE'
        """)
    List<Integer> findActiveStaffAccountIds(@Param("stationId") Integer stationId);
}
