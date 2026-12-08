package com.example.QuanLyChoThueXeDien.Cloudinary;

import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.*;

@Component
@RequiredArgsConstructor
public class CloudinaryHandoverImages {
    private static final int MAX_IMAGES = 10;
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Logger logger = LoggerFactory.getLogger(CloudinaryHandoverImages.class);
    private final CloudinaryConnection connection;

    public static String folderForRental(Integer rentalId) {
        if (rentalId == null || rentalId <= 0) {
            throw new IllegalArgumentException("Mã đơn thuê không hợp lệ.");
        }
        return "handover-images/don-" + rentalId;
    }

    /** Upload sẽ tự tạo handover-images/don-{mã đơn}; trả ID để dọn ảnh nếu lưu đơn lỗi. */
    public List<String> uploadImages(Integer rentalId, List<MultipartFile> files) {
        return uploadToFolder(folderForRental(rentalId), files);
    }

    /** Dùng chung cho ảnh giao xe và ảnh trả xe; folder do server tạo từ mã đơn, không lấy từ client. */
    List<String> uploadToFolder(String folder, List<MultipartFile> files) {
        var images = validateImages(files);
        if (images.isEmpty()) {
            return List.of();
        }
        if (!connection.isConfigured()) {
            throw new IllegalArgumentException("Chưa cấu hình Cloudinary. Vui lòng kiểm tra file .env.");
        }

        List<String> uploadedIds = new ArrayList<>();
        try {
            for (ImageFile image : images) {
                String publicId = folder + "/" + UUID.randomUUID();
                // Giữ ID trước request để dọn được cả trường hợp upload xong nhưng response lỗi.
                uploadedIds.add(publicId);
                var form = connection.sign(Map.of(
                        "asset_folder", folder,
                        "public_id", publicId,
                        "type", "upload",
                        "overwrite", "false",
                        "timestamp", Long.toString(Instant.now().getEpochSecond())));
                form.add("file", "data:" + image.mimeType() + ";base64,"
                        + Base64.getEncoder().encodeToString(image.bytes()));
                Map<?, ?> result = connection.client().post().uri("/image/upload")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form).retrieve().body(Map.class);
                if (result == null || !publicId.equals(result.get("public_id"))
                        || !folder.equals(result.get("asset_folder")) || !"upload".equals(result.get("type"))) {
                    throw new IllegalArgumentException("Cloudinary chưa xác nhận ảnh đã tải lên đúng thư mục.");
                }
            }
            return List.copyOf(uploadedIds);
        } catch (RestClientException | IllegalArgumentException exception) {
            deleteImages(uploadedIds);
            // Chỉ log mã HTTP hoặc loại lỗi, không log request chứa thông tin xác thực.
            if (exception instanceof RestClientResponseException response) {
                int status = response.getStatusCode().value();
                logger.warn("Không thể upload ảnh vào {} (Cloudinary HTTP {})", folder, status);
                if (status == 403) {
                    throw new IllegalArgumentException("Cloudinary từ chối upload ảnh (HTTP 403). "
                            + "Vui lòng cấp cho API key quyền tạo/upload ảnh và tạo thư mục con trong " + folder + ".");
                }
            } else {
                logger.warn("Không thể upload ảnh vào {} ({})", folder, exception.getClass().getSimpleName());
            }
            throw new IllegalArgumentException("Không tải được ảnh. Vui lòng thử lại.");
        }
    }

    /** Kiểm tra cả lô trước khi upload; không nén hoặc thay đổi ảnh gốc. */
    private List<ImageFile> validateImages(List<MultipartFile> files) {
        if (files == null) {
            return List.of();
        }
        // Trình duyệt gửi một phần file rỗng khi nhân viên không chọn ảnh.
        var selected = files.stream().filter(file -> file != null
                && !(file.isEmpty() && (file.getOriginalFilename() == null || file.getOriginalFilename().isBlank())))
                .toList();
        if (selected.size() > MAX_IMAGES) {
            throw new IllegalArgumentException("Mỗi biên bản tối đa " + MAX_IMAGES + " ảnh.");
        }
        List<ImageFile> images = new ArrayList<>();
        for (MultipartFile file : selected) {
            if (file.isEmpty() || file.getSize() > MAX_IMAGE_BYTES) {
                throw new IllegalArgumentException("Ảnh không được rỗng và mỗi ảnh tối đa 5 MiB.");
            }
            try {
                byte[] bytes = file.getBytes();
                try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                    var readers = ImageIO.getImageReaders(input);
                    if (!readers.hasNext()) {
                        throw new IllegalArgumentException("Chỉ hỗ trợ ảnh JPEG, PNG hoặc WebP hợp lệ.");
                    }
                    var reader = readers.next();
                    try {
                        String format = reader.getFormatName().toLowerCase(Locale.ROOT);
                        if (!Set.of("jpeg", "png", "webp").contains(format)) {
                            throw new IllegalArgumentException("Chỉ hỗ trợ ảnh JPEG, PNG hoặc WebP hợp lệ.");
                        }
                        reader.setInput(input);
                        if ((long) reader.getWidth(0) * reader.getHeight(0) > 40_000_000 || reader.read(0) == null) {
                            throw new IllegalArgumentException("Ảnh không hợp lệ hoặc lớn hơn 40 triệu điểm ảnh.");
                        }
                        images.add(new ImageFile(bytes, "image/" + format));
                    } finally {
                        reader.dispose();
                    }
                }
            } catch (IOException exception) {
                throw new IllegalArgumentException("Không đọc được ảnh. Vui lòng chọn lại ảnh.");
            }
        }
        return images;
    }

    /** Chỉ dọn những ảnh vừa upload khi thao tác thất bại, không xóa cả thư mục. */
    public void deleteImages(List<String> publicIds) {
        for (String publicId : publicIds) {
            try {
                var form = connection.sign(Map.of("public_id", publicId, "type", "upload",
                        "invalidate", "true", "timestamp", Long.toString(Instant.now().getEpochSecond())));
                Map<?, ?> result = connection.client().post().uri("/image/destroy")
                        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .body(form).retrieve().body(Map.class);
                if (result == null || !Set.of("ok", "not found").contains(Objects.toString(result.get("result"), ""))) {
                    logger.warn("Cloudinary chưa xác nhận dọn ảnh giao xe {}", publicId);
                }
            } catch (RestClientException exception) {
                logger.warn("Không thể dọn ảnh giao xe {}", publicId);
            }
        }
    }

    private record ImageFile(byte[] bytes, String mimeType) { }
}
