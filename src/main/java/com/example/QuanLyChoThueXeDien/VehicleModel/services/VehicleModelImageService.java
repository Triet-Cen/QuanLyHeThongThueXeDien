package com.example.QuanLyChoThueXeDien.VehicleModel.services;

import com.example.QuanLyChoThueXeDien.VehicleModel.dtos.VehicleModelImageForm;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModel;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImage;
import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImageType;
import com.example.QuanLyChoThueXeDien.VehicleModel.repositories.VehicleModelImageRepository;
import com.example.QuanLyChoThueXeDien.VehicleModel.repositories.VehicleModelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class VehicleModelImageService {
    private static final String NOT_FOUND = "Không tìm thấy hình ảnh mẫu xe.";

    private final VehicleModelImageRepository repository;
    private final VehicleModelRepository modelRepository;
    private final VehicleModelImageStorage storage;

    public List<VehicleModelImage> search(String keyword, Integer modelId, VehicleModelImageType type) {
        return repository.search(keyword == null || keyword.isBlank() ? null : keyword.strip(), modelId, type);
    }

    public Optional<VehicleModelImage> findById(Integer id) {
        return repository.findWithModelByImageId(id);
    }

    public List<VehicleModelImage> findByModel(Integer modelId) {
        return repository.findByVehicleModel_ModelIdOrderByImageIdAsc(modelId);
    }

    @Transactional
    public void save(Integer id, VehicleModelImageForm form) {
        VehicleModelImage image = id == null ? new VehicleModelImage()
                : repository.findWithModelByImageId(id).orElseThrow(() -> new IllegalArgumentException(NOT_FOUND));
        VehicleModel model = modelRepository.findById(form.getModelId())
                .orElseThrow(() -> new IllegalArgumentException("Mẫu xe đã chọn không còn tồn tại."));
        VehicleModel oldModel = image.getVehicleModel();
        String oldUrl = image.getImageUrl();
        String newUrl = resolveUrl(form, oldUrl);

        image.update(model, newUrl, form.getImageType());
        repository.saveAndFlush(image);
        syncThumbnail(model);
        if (oldModel != null && !oldModel.getModelId().equals(model.getModelId())) {
            syncThumbnail(oldModel);
        }
        deleteFileAfterCommit(oldUrl);
    }

    @Transactional
    public void delete(Integer id) {
        VehicleModelImage image = repository.findWithModelByImageId(id)
                .orElseThrow(() -> new IllegalArgumentException(NOT_FOUND));
        repository.delete(image);
        repository.flush();
        syncThumbnail(image.getVehicleModel());
        deleteFileAfterCommit(image.getImageUrl());
    }

    private String resolveUrl(VehicleModelImageForm form, String currentUrl) {
        if (form.getImageFile() != null && !form.getImageFile().isEmpty()) {
            String uploaded = storage.save(form.getImageFile());
            onCompletion(TransactionSynchronization.STATUS_ROLLED_BACK, uploaded);
            return uploaded;
        }
        if (form.getImageUrl() != null && !form.getImageUrl().isBlank()) {
            String url = form.getImageUrl().strip();
            if (!url.startsWith("/images/") || url.contains("..")) {
                throw new IllegalArgumentException("Đường dẫn ảnh phải bắt đầu bằng /images/.");
            }
            return url;
        }
        if (currentUrl == null) {
            throw new IllegalArgumentException("Vui lòng chọn ảnh hoặc nhập đường dẫn ảnh.");
        }
        return currentUrl;
    }

    private void syncThumbnail(VehicleModel model) {
        List<VehicleModelImage> images = findByModel(model.getModelId());
        model.changeImage(images.stream()
                .filter(image -> image.getImageType() == VehicleModelImageType.FRONT).findFirst()
                .or(() -> images.stream().findFirst())
                .map(VehicleModelImage::getImageUrl).orElse(null));
    }

    private void deleteFileAfterCommit(String url) {
        // Nhiều dòng có thể dùng chung một file do Admin nhập lại đường dẫn đã upload.
        if (url != null && !repository.existsByImageUrl(url)) {
            onCompletion(TransactionSynchronization.STATUS_COMMITTED, url);
        }
    }

    private void onCompletion(int expectedStatus, String url) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == expectedStatus) storage.delete(url);
            }
        });
    }
}
