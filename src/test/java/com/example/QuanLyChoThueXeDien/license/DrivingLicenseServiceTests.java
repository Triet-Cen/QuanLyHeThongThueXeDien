package com.example.QuanLyChoThueXeDien.license;
import com.example.QuanLyChoThueXeDien.Cloudinary.CloudinaryLicenseImages;
import com.example.QuanLyChoThueXeDien.auth.entities.CustomerProfile;
import com.example.QuanLyChoThueXeDien.auth.repositories.CustomerProfileRepository;
import com.example.QuanLyChoThueXeDien.license.dtos.DrivingLicenseForm;
import com.example.QuanLyChoThueXeDien.license.entities.*;
import com.example.QuanLyChoThueXeDien.license.repositories.*;
import com.example.QuanLyChoThueXeDien.license.services.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.transaction.support.*;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class DrivingLicenseServiceTests {
    private static final String CLOUD_IMAGE = "cloudinary:8aa26275-4a03-45f0-bd8e-dce4c3579bf3.jpg";
    private static final byte[] IMAGE_BYTES = {1, 2, 3};

    DrivingLicenseRepository licenses = mock(DrivingLicenseRepository.class);
    CustomerProfileRepository customers = mock(CustomerProfileRepository.class);
    LicenseVerifierRepository staff = mock(LicenseVerifierRepository.class);
    LicenseImageStorage images = mock(LicenseImageStorage.class);
    CloudinaryLicenseImages cloudinary = mock(CloudinaryLicenseImages.class);
    com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository accounts = mock(com.example.QuanLyChoThueXeDien.auth.repositories.AccountRepository.class);
    DrivingLicenseService service = new DrivingLicenseService(licenses, customers, staff, images, cloudinary,
            mock(EntityManager.class), accounts);
    CustomerProfile customer = new CustomerProfile();
    DrivingLicense license = new DrivingLicense();
    DrivingLicenseForm form = new DrivingLicenseForm();
    @BeforeEach void setup() {
        var reviewer = new com.example.QuanLyChoThueXeDien.auth.entities.Account();
        reviewer.setRole("STAFF"); reviewer.setStatus("ACTIVE");
        when(accounts.findByEmail("staff")).thenReturn(Optional.of(reviewer));
        customer.setPhone("0901234567");
        license.setLicenseId(1); license.setCustomer(customer); license.setLicenseNumber("123");
        license.setLicenseClass("B"); license.setIssueDate(LocalDate.of(2020,1,1));
        license.setExpiryDate(LocalDate.now().plusYears(1)); license.setImagePath("old.jpg");
        license.setVerificationStatus(DrivingLicense.VERIFIED);
        when(customers.findByAccount_Email("customer")).thenReturn(Optional.of(customer));
        when(licenses.findByCustomer_Account_Email("customer")).thenReturn(Optional.of(license));
        when(licenses.findForUpdate(1)).thenReturn(Optional.of(license));
        when(staff.findByAccount_Email("staff")).thenReturn(Optional.of(new LicenseVerifier()));
        form.setLicenseNumber("123"); form.setLicenseClass("B");
        form.setIssueDate(LocalDate.of(2021,1,1)); form.setExpiryDate(LocalDate.of(2030,1,1));
        when(cloudinary.newReference("old.jpg")).thenReturn(CLOUD_IMAGE);
        when(images.read("old.jpg")).thenReturn(IMAGE_BYTES);
    }
    // ==================== Xác minh tại trạm ====================
    final LocalDate rentalEnd = LocalDate.of(2029, 6, 1);

    @Test void stationVerificationCreatesLicenseWithoutImage() {
        when(licenses.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        service.verifyAtStation("staff", customer, null, form, rentalEnd);
        var saved = org.mockito.ArgumentCaptor.forClass(DrivingLicense.class);
        verify(licenses).saveAndFlush(saved.capture());
        assertSame(customer, saved.getValue().getCustomer());
        assertEquals("123", saved.getValue().getLicenseNumber());
        assertEquals("B", saved.getValue().getLicenseClass());
        assertEquals(DrivingLicense.VERIFIED, saved.getValue().getVerificationStatus());
        assertNull(saved.getValue().getImagePath());
        assertNotNull(saved.getValue().getVerifiedBy()); assertNotNull(saved.getValue().getReviewedBy());
        assertNotNull(saved.getValue().getVerifiedAt());
    }

    @Test void stationVerificationKeepsImageWhenDetailsMatchAndDropsItWhenChanged() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        form.setIssueDate(license.getIssueDate()); form.setExpiryDate(license.getExpiryDate());
        service.verifyAtStation("staff", customer, license, form, LocalDate.now());
        assertEquals("old.jpg", license.getImagePath());
        assertEquals(DrivingLicense.VERIFIED, license.getVerificationStatus());

        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        form.setLicenseNumber("456");
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.verifyAtStation("staff", customer, license, form, LocalDate.now());
            assertNull(license.getImagePath());
            assertEquals("456", license.getLicenseNumber());
            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            verify(images).delete("old.jpg");
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }

    @Test void stationVerificationRejectsDuplicateNumberAndExpiryBeforeReturn() {
        DrivingLicense other = new DrivingLicense(); other.setLicenseId(2);
        when(licenses.findByLicenseNumber("123")).thenReturn(Optional.of(other));
        assertThrows(IllegalArgumentException.class, () -> service.verifyAtStation("staff", customer, null, form, rentalEnd));
        when(licenses.findByLicenseNumber("123")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
            () -> service.verifyAtStation("staff", customer, null, form, form.getExpiryDate().plusDays(1)));
        form.setExpiryDate(form.getIssueDate());
        assertThrows(IllegalArgumentException.class, () -> service.verifyAtStation("staff", customer, null, form, rentalEnd));
        verify(licenses, never()).saveAndFlush(any());
    }

    @Test void licenseWithoutImageReturns404AndCannotBeApprovedOnline() {
        license.setImagePath(null); license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.ownImage("customer"));
        assertThrows(IllegalArgumentException.class, () -> service.verify(1, "staff", null, DrivingLicense.VERIFIED));
    }

    @Test void replacementResetsVerificationAndCleansImagesOnlyAfterCommit() {
        when(images.save(null)).thenReturn("new.jpg");
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.submit("customer", form);
            assertEquals(DrivingLicense.UNVERIFIED, license.getVerificationStatus());
            assertNull(license.getVerifiedBy()); assertNull(license.getVerifiedAt());
            verify(images, never()).delete(anyString());
            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            verify(images).delete("old.jpg");
            verifyNoInteractions(cloudinary);
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
    @Test void rollbackRemovesNewImageAndKeepsOldImage() {
        when(images.save(null)).thenReturn("new.jpg");
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.submit("customer", form);
            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            verify(images).delete("new.jpg"); verify(images, never()).delete("old.jpg");
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
    @Test void duplicateNumberPreservesCurrentLicense() {
        DrivingLicense other = new DrivingLicense(); other.setLicenseId(2);
        when(licenses.findByLicenseNumber("123")).thenReturn(Optional.of(other));
        assertThrows(IllegalArgumentException.class, () -> service.submit("customer", form));
        assertEquals("old.jpg", license.getImagePath()); verifyNoInteractions(images);
    }
    @Test void equalDatesAndWrongClassAreRejected() {
        form.setExpiryDate(form.getIssueDate());
        assertThrows(IllegalArgumentException.class, () -> service.submit("customer", form));
        form.setExpiryDate(LocalDate.of(2030,1,1)); form.setLicenseClass("A");
        assertThrows(IllegalArgumentException.class, () -> service.submit("customer", form));
        verifyNoInteractions(images);
    }
    @Test void staleReviewDoesNotApproveReplacement() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        assertThrows(IllegalArgumentException.class, () -> service.verify(1,"staff","stale.jpg",DrivingLicense.VERIFIED));
        assertEquals(DrivingLicense.UNVERIFIED, license.getVerificationStatus());
        verifyNoInteractions(cloudinary);
    }
    @Test void expiredLicenseCannotBeApprovedButCanBeRejected() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        license.setExpiryDate(LocalDate.now().minusDays(2));
        assertThrows(IllegalArgumentException.class, () -> service.verify(1,"staff","old.jpg",DrivingLicense.VERIFIED));
        service.verify(1,"staff","old.jpg",DrivingLicense.REJECTED);
        assertEquals(DrivingLicense.REJECTED, license.getVerificationStatus());
        assertNotNull(license.getVerifiedBy()); assertNotNull(license.getVerifiedAt());
        verifyNoInteractions(cloudinary);
    }
    @Test void approvalRecordsStaffAndMovesImageToCloudinary() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.verify(1, "staff", "old.jpg", DrivingLicense.VERIFIED);
            assertEquals(DrivingLicense.VERIFIED, license.getVerificationStatus());
            assertNotNull(license.getVerifiedAt()); assertNotNull(license.getVerifiedBy());
            assertEquals(CLOUD_IMAGE, license.getImagePath());
            verify(cloudinary).upload(CLOUD_IMAGE, IMAGE_BYTES);
            verify(images, never()).delete("old.jpg");

            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            verify(images).delete("old.jpg");
            when(cloudinary.read(CLOUD_IMAGE)).thenReturn(IMAGE_BYTES);
            var image = service.ownImage("customer");
            assertArrayEquals(IMAGE_BYTES, image.bytes());
            assertEquals("image/jpeg", image.contentType());
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
    @Test void failedCloudUploadPreservesUnverifiedLicenseAndLocalImage() {
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        doThrow(new IllegalArgumentException("Cloudinary unavailable")).when(cloudinary).upload(CLOUD_IMAGE, IMAGE_BYTES);
        TransactionSynchronizationManager.initSynchronization();
        try {
            assertThrows(IllegalArgumentException.class,
                    () -> service.verify(1, "staff", "old.jpg", DrivingLicense.VERIFIED));
            assertEquals(DrivingLicense.UNVERIFIED, license.getVerificationStatus());
            assertEquals("old.jpg", license.getImagePath());

            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK);
            verify(cloudinary).delete(CLOUD_IMAGE);
            verify(images, never()).delete("old.jpg");
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
    @Test void rejectingAnApprovedLicenseRestoresItsLocalImageAndRemovesTheCloudCopy() {
        license.setImagePath(CLOUD_IMAGE);
        when(cloudinary.read(CLOUD_IMAGE)).thenReturn(IMAGE_BYTES);
        when(images.restore(IMAGE_BYTES, false)).thenReturn("restored.jpg");
        TransactionSynchronizationManager.initSynchronization();
        try {
            service.verify(1, "staff", CLOUD_IMAGE, DrivingLicense.REJECTED);
            assertEquals(DrivingLicense.REJECTED, license.getVerificationStatus());
            assertEquals("restored.jpg", license.getImagePath());
            verify(cloudinary, never()).delete(CLOUD_IMAGE);

            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
            verify(cloudinary).delete(CLOUD_IMAGE);
        } finally { TransactionSynchronizationManager.clearSynchronization(); }
    }
    @Test void missingStaffProfileIsForbidden() {
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.list("unknown"));
    }
    @Test void rentalMustBeCoveredThroughEndDate() {
        assertTrue(service.eligibleForRental("customer", LocalDate.now().plusDays(1)));
        assertFalse(service.eligibleForRental("customer", LocalDate.now().plusYears(2)));
        license.setVerificationStatus(DrivingLicense.UNVERIFIED);
        assertFalse(service.eligibleForRental("customer", LocalDate.now().plusDays(1)));
    }
}
