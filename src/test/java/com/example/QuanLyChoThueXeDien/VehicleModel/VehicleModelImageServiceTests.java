package com.example.QuanLyChoThueXeDien.VehicleModel;

import com.example.QuanLyChoThueXeDien.VehicleModel.dtos.VehicleModelImageForm;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImage;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImageType;
import com.example.QuanLyChoThueXeDien.VehicleModel.repositories.VehicleModelImageRepository;
import com.example.QuanLyChoThueXeDien.VehicleModel.repositories.VehicleModelRepository;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelImageService;
import com.example.QuanLyChoThueXeDien.VehicleModel.services.VehicleModelImageStorage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VehicleModelImageServiceTests {
    private static final String UPLOADED = "/images/models/new.png";

    VehicleModelImageRepository repository = mock(VehicleModelImageRepository.class);
    VehicleModelRepository models = mock(VehicleModelRepository.class);
    VehicleModelImageStorage storage = mock(VehicleModelImageStorage.class);
    VehicleModelImageService service = new VehicleModelImageService(repository, models, storage);
    VehicleModel model = new VehicleModel();

    @BeforeEach
    void setup() {
        TransactionSynchronizationManager.initSynchronization();
        ReflectionTestUtils.setField(model, "modelId", 1);
        when(models.findById(1)).thenReturn(Optional.of(model));
    }

    @AfterEach
    void cleanup() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void addingFrontReplacesBackAsThumbnail() {
        var back = image("/images/vehicles/back.png", VehicleModelImageType.BACK);
        when(repository.findByVehicleModel_ModelIdOrderByImageIdAsc(1)).thenReturn(List.of(back,
                image("/images/vehicles/front.png", VehicleModelImageType.FRONT)));

        service.save(null, form("/images/vehicles/front.png"));

        assertEquals("/images/vehicles/front.png", model.getImageUrl());
    }

    @Test
    void deletingLastImageClearsThumbnailAndRemovesFileOnlyAfterCommit() {
        var last = image("/images/models/old.png", VehicleModelImageType.FRONT);
        model.changeImage(last.getImageUrl());
        when(repository.findWithModelByImageId(9)).thenReturn(Optional.of(last));
        when(repository.findByVehicleModel_ModelIdOrderByImageIdAsc(1)).thenReturn(List.of());

        service.delete(9);

        assertNull(model.getImageUrl());
        verify(storage, never()).delete(any());
        complete(TransactionSynchronization.STATUS_COMMITTED);
        verify(storage).delete("/images/models/old.png");
    }

    @ParameterizedTest
    @ValueSource(strings = {"javascript:alert(1)", "https://example.com/a.png", "/images/../admin"})
    void rejectsPathOutsideImages(String url) {
        assertThrows(IllegalArgumentException.class, () -> service.save(null, form(url)));
        verify(repository, never()).saveAndFlush(any());
    }

    @Test
    void newImageNeedsFileOrPath() {
        var error = assertThrows(IllegalArgumentException.class, () -> service.save(null, form(" ")));
        assertEquals("Vui lòng chọn ảnh hoặc nhập đường dẫn ảnh.", error.getMessage());
    }

    @Test
    void rollbackRemovesOnlyTheUploadedFile() {
        var current = image("/images/models/old.png", VehicleModelImageType.FRONT);
        when(repository.findWithModelByImageId(9)).thenReturn(Optional.of(current));
        when(storage.save(any())).thenReturn(UPLOADED);
        var form = form(null);
        form.setImageFile(new MockMultipartFile("imageFile", "a.png", "image/png", new byte[]{1}));

        service.save(9, form);
        complete(TransactionSynchronization.STATUS_ROLLED_BACK);

        verify(storage).delete(UPLOADED);
        verify(storage, never()).delete("/images/models/old.png");
    }

    @Test
    void editingWithoutNewImageKeepsCurrentFile() {
        var current = image("/images/models/old.png", VehicleModelImageType.BACK);
        when(repository.findWithModelByImageId(9)).thenReturn(Optional.of(current));
        when(repository.existsByImageUrl("/images/models/old.png")).thenReturn(true);

        service.save(9, form(null));
        complete(TransactionSynchronization.STATUS_COMMITTED);

        assertEquals("/images/models/old.png", current.getImageUrl());
        verify(storage, never()).delete(any());
    }

    private void complete(int status) {
        TransactionSynchronizationManager.getSynchronizations().forEach(sync -> sync.afterCompletion(status));
    }

    private VehicleModelImage image(String url, VehicleModelImageType type) {
        var image = new VehicleModelImage();
        image.update(model, url, type);
        return image;
    }

    private VehicleModelImageForm form(String url) {
        var form = new VehicleModelImageForm();
        form.setModelId(1);
        form.setImageType(VehicleModelImageType.FRONT);
        form.setImageUrl(url);
        return form;
    }
}
