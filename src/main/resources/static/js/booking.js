"use strict";
// Đăng ký trước phần khóa nút: lần bấm đầu chỉ mở hộp xác nhận, nút trong hộp mới gửi form.
document.querySelectorAll("form[data-confirm]").forEach(form => {
    const dialog = document.getElementById(form.dataset.confirm);
    form.addEventListener("submit", event => {
        if (dialog.contains(event.submitter)) return;
        event.preventDefault();
        event.stopImmediatePropagation();
        dialog.showModal();
    });
    dialog.addEventListener("click", event => {
        if (event.target === dialog || event.target.closest("[data-close]")) dialog.close();
    });
});
document.querySelectorAll("[data-booking-submit]").forEach(form => {
    form.addEventListener("submit", event => {
        for (const control of form.elements) if (control.type === "submit") control.disabled = true;
        const button = event.submitter;
        if (!button?.dataset.busy) return;
        button.textContent = button.dataset.busy;
        button.insertAdjacentHTML("afterbegin", '<span class="spinner" aria-hidden="true"></span>');
    });
});
const toast = document.querySelector("[data-toast]");
if (toast) setTimeout(() => toast.remove(), 4500);
const countdown = document.querySelector("[data-hold-countdown]");
if (countdown) {
    const serverNow = Number(countdown.dataset.serverNow);
    const holdUntil = Number(countdown.dataset.holdUntil);
    const started = performance.now();
    let timer;
    const update = () => {
        const remaining = Math.max(0, Math.ceil((holdUntil - serverNow - (performance.now() - started)) / 1000));
        countdown.textContent = `${Math.floor(remaining / 60)}:${String(remaining % 60).padStart(2, "0")}`;
        if (remaining === 0) {
            document.querySelectorAll("[data-active-hold]").forEach(element => { element.hidden = true; });
            document.querySelector("#cancel-dialog[open]")?.close();
            const message = document.querySelector("[data-expired-message]");
            message.hidden = false;
            message.querySelector("p").textContent = "Đã đến hạn giữ lịch. Vui lòng cập nhật trạng thái từ hệ thống hoặc tìm xe lại.";
            clearInterval(timer);
        }
    };
    timer = setInterval(update, 1000);
    update();
}
