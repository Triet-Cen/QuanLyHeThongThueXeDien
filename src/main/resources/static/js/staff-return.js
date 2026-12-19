document.addEventListener('DOMContentLoaded', () => {
    wireDamageToggle();
    wireCashDialog();
    wireCompleteConfirm();
});

// Hiện khối mức độ + phí hư hỏng, và bắt buộc nhập, khi chọn "Hư hỏng".
function wireDamageToggle() {
    const condition = document.getElementById('return-condition');
    const block = document.getElementById('damage-block');
    if (!condition || !block) {
        return;
    }
    const severity = document.getElementById('damage-severity');
    const fee = document.getElementById('damage-fee');

    const sync = () => {
        const damaged = condition.value === 'DAMAGED';
        block.hidden = !damaged;
        severity.required = damaged;
        fee.required = damaged;
        if (!damaged) {
            severity.value = '';
            fee.value = '0';
        }
    };
    condition.addEventListener('change', sync);
    sync();
}

// Thu tiền mặt: hỏi xác nhận kèm số tiền trước khi gửi.
function wireCashDialog() {
    const form = document.getElementById('cash-form');
    const dialog = document.getElementById('cash-dialog');
    if (!form || !dialog) {
        return;
    }
    const submitButton = form.querySelector('button[type="submit"]');
    const desc = document.getElementById('cash-desc');
    let confirmed = false;

    form.addEventListener('submit', (event) => {
        if (confirmed) {
            return;
        }
        event.preventDefault();
        const amount = submitButton.getAttribute('data-amount');
        desc.textContent = 'Bạn xác nhận đã nhận đủ ' + amount + 'đ tiền mặt từ khách?';
        dialog.showModal();
    });
    document.getElementById('cash-cancel').addEventListener('click', () => dialog.close());
    document.getElementById('cash-confirm').addEventListener('click', () => {
        confirmed = true;
        dialog.close();
        form.requestSubmit();
    });
}

function wireCompleteConfirm() {
    const form = document.getElementById('complete-form');
    if (!form) {
        return;
    }
    form.addEventListener('submit', (event) => {
        if (!window.confirm('Hoàn tất trả xe và kết thúc đơn?')) {
            event.preventDefault();
        }
    });
}
