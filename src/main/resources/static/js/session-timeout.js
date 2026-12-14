// Chờ thêm 5 giây để chắc chắn session trên server đã hết hạn trước khi chuyển trang
setTimeout(() => location.href = "/login?expired", (15 * 60 + 5) * 1000);