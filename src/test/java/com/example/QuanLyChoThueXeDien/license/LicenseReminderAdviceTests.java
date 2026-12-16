package com.example.QuanLyChoThueXeDien.license;

import com.example.QuanLyChoThueXeDien.license.controllers.LicenseReminderAdvice;
import com.example.QuanLyChoThueXeDien.license.entities.DrivingLicense;
import com.example.QuanLyChoThueXeDien.license.services.DrivingLicenseService;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class LicenseReminderAdviceTests {
    DrivingLicenseService licenses = mock(DrivingLicenseService.class);
    LicenseReminderAdvice advice = new LicenseReminderAdvice(licenses);

    @Test void onlyRemindsCustomersWithoutVerifiedLicense() {
        var customer = new UsernamePasswordAuthenticationToken("kh@test.vn", null, AuthorityUtils.createAuthorityList("ROLE_CUSTOMER"));
        var staff = new UsernamePasswordAuthenticationToken("nv@test.vn", null, AuthorityUtils.createAuthorityList("ROLE_STAFF"));

        assertNull(advice.licenseReminder(null));
        assertNull(advice.licenseReminder(staff));
        verifyNoInteractions(licenses);

        assertTrue(advice.licenseReminder(customer).contains("GPLX hạng B bản gốc đến trạm"));

        var license = new DrivingLicense();
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        when(licenses.own("kh@test.vn")).thenReturn(license);
        assertTrue(advice.licenseReminder(customer).contains(DrivingLicense.UNVERIFIED));

        license.setVerificationStatus(DrivingLicense.VERIFIED);
        assertNull(advice.licenseReminder(customer));
    }
}
