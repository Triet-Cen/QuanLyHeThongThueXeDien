document.addEventListener('DOMContentLoaded', () => {
    wireDamageToggle();
    wireNoPhotoDialog();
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

// Q2: thiếu ảnh thì hỏi lại; server vẫn kiểm cờ confirmNoPhoto.
function wireNoPhotoDialog() {
    const form = document.getElementById('return-form');
    const dialog = document.getElementById('no-photo-dialog');
    if (!form || !dialog) {
        return;
    }
    const images = document.getElementById('return-images');
    const confirmNoPhoto = document.getElementById('confirm-no-photo');

    form.addEventListener('submit', (event) => {
        if (images.files.length > 0 || confirmNoPhoto.value === 'true') {
            return;
        }
        event.preventDefault();
        dialog.showModal();
    });
    document.getElementById('no-photo-back').addEventListener('click', () => {
        dialog.close();
        images.focus();
    });
    document.getElementById('no-photo-continue').addEventListener('click', () => {
        confirmNoPhoto.value = 'true';
        dialog.close();
        form.requestSubmit();
    });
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
