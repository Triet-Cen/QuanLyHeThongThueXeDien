package com.example.QuanLyChoThueXeDien.admin.dtos;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StaffForm {
    /** Chỉ kiểm tra khi tạo mới: khi sửa, email và mật khẩu bị bỏ qua. */
    public interface Create {}

    @NotBlank(message="Vui lòng nhập email.",groups=Create.class)
    @Email(message="Email không hợp lệ.",groups=Create.class)
    @Size(max=50,message="Email tối đa 50 ký tự.",groups=Create.class)
    @Pattern(regexp="[^@]+@[^@.]+(\\.[^@.]+)+",message="Phần sau @ phải có dấu chấm, ví dụ ten@gmail.com.",groups=Create.class)
    private String email;

    @NotBlank(message="Vui lòng nhập mật khẩu.",groups=Create.class)
    private String password;

    @NotBlank(message="Vui lòng xác nhận mật khẩu.",groups=Create.class)
    private String confirmPassword;

    @NotBlank(message="Vui lòng nhập họ tên.")
    @Size(max=255,message="Họ tên tối đa 255 ký tự.")
    private String fullName;

    @NotBlank(message="Vui lòng nhập số điện thoại.")
    @Pattern(regexp="^0\\d{9}$",message="Số điện thoại phải gồm 10 chữ số và bắt đầu bằng 0.")
    private String phone;

    @NotNull(message="Vui lòng chọn trạm.")
    private Integer stationId;
}
