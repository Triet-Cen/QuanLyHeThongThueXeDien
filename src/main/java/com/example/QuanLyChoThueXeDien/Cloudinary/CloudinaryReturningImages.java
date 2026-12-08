package com.example.QuanLyChoThueXeDien.Cloudinary;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;


@Component
@RequiredArgsConstructor
public class CloudinaryReturningImages {
    private final CloudinaryHandoverImages uploader;

    public static String folderForRental(Integer rentalId) {
        if (rentalId == null || rentalId <= 0) {
            throw new IllegalArgumentException("Mã đơn thuê không hợp lệ.");
        }
        return "return-images/don-" + rentalId;
    }

    /** Upload vào return-images/don-{mã đơn}; trả ID để dọn ảnh nếu lưu biên bản lỗi. */
    public List<String> uploadImages(Integer rentalId, List<MultipartFile> files) {
        return uploader.uploadToFolder(folderForRental(rentalId), files);
    }

    public void deleteImages(List<String> publicIds) {
        uploader.deleteImages(publicIds);
    }
}
