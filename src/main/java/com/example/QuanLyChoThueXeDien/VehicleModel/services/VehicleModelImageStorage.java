package com.example.QuanLyChoThueXeDien.VehicleModel.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Service
public class VehicleModelImageStorage {
    public static final Path ROOT = Path.of("uploads", "vehicle-models").toAbsolutePath().normalize();
    public static final String URL_PREFIX = "/images/models/";
    private static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;
    private static final Logger logger = LoggerFactory.getLogger(VehicleModelImageStorage.class);

    public String save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ảnh mẫu xe.");
        }
        if (file.getSize() > MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Ảnh mẫu xe tối đa 5 MB.");
        }
        try {
            byte[] data = file.getBytes();
            String name = System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8)
                    + extension(data);
            Files.createDirectories(ROOT);
            Files.write(ROOT.resolve(name), data, StandardOpenOption.CREATE_NEW);
            return URL_PREFIX + name;
        } catch (IOException e) {
            throw new IllegalArgumentException("Không thể đọc hoặc lưu ảnh mẫu xe. Vui lòng thử lại.", e);
        }
    }

    public void delete(String imageUrl) {
        if (imageUrl == null || !imageUrl.startsWith(URL_PREFIX)) {
            return;
        }
        try {
            Path file = ROOT.resolve(imageUrl.substring(URL_PREFIX.length())).normalize();
            if (ROOT.equals(file.getParent())) {
                Files.deleteIfExists(file);
            }
        } catch (IOException | RuntimeException e) {
            logger.warn("Không thể xóa file ảnh mẫu xe {}", imageUrl, e);
        }
    }

    private String extension(byte[] data) throws IOException {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(data))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Chỉ hỗ trợ ảnh JPEG hoặc PNG hợp lệ.");
            }
            var reader = readers.next();
            try {
                boolean png = reader.getFormatName().equalsIgnoreCase("png");
                if (!png && !reader.getFormatName().equalsIgnoreCase("jpeg")) {
                    throw new IllegalArgumentException("Chỉ hỗ trợ ảnh JPEG hoặc PNG hợp lệ.");
                }
                reader.setInput(input);
                if ((long) reader.getWidth(0) * reader.getHeight(0) > 40_000_000 || reader.read(0) == null) {
                    throw new IllegalArgumentException("Ảnh không hợp lệ hoặc lớn hơn 40 triệu điểm ảnh.");
                }
                return png ? ".png" : ".jpg";
            } finally {
                reader.dispose();
            }
        }
    }
}
