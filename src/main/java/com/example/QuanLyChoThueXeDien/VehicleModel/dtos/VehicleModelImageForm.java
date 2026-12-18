package com.example.QuanLyChoThueXeDien.VehicleModel.dtos;

import com.example.QuanLyChoThueXeDien.VehicleModel.entities.VehicleModelImageType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;
import org.springframework.web.multipart.MultipartFile;

@Getter
@Setter
public class VehicleModelImageForm {

    @NotNull(message = "Vui lòng chọn mẫu xe.")
    private Integer modelId;

    @NotNull(message = "Vui lòng chọn loại hình ảnh.")
    private VehicleModelImageType imageType;

    @Size(max = 2048, message = "Đường dẫn ảnh tối đa 2048 ký tự.")
    private String imageUrl;

    private MultipartFile imageFile;
}
