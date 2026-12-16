(() => {
    const modal = document.getElementById("pickup-modal");
    const form = document.getElementById("pickup-form");

    const title = document.getElementById("modal-title");
    const description = document.getElementById("modal-description");
    const rentalLabel = document.getElementById("modal-rental-label");

    const actionInput = document.getElementById("modal-action");
    const rentalInput = document.getElementById("modal-rental-id");

    const submitButton = document.getElementById("modal-submit");
    const cancelButton = document.getElementById("modal-cancel");
    const imageField = document.getElementById("handover-image-field");
    const imageInput = document.getElementById("handover-images");
    const rejectField = document.getElementById("license-reject-field");
    let handoverRentalId = null;

    let openingButton = null;
    let submitting = false;

    // Nội dung tương ứng với từng thao tác.
    const modalContents = {
        confirm: {
            title: "Confirm Vehicle Pickup",
            description:
                "Confirm that the vehicle has been delivered to the customer?",
            buttonText: "Confirm Pickup",
            buttonClass: "btn btn-primary"
        },

        "no-show": {
            title: "Mark Rental As No Show",
            description:
                "Customer did not arrive to pick up the vehicle. Are you sure?",
            buttonText: "Mark No Show",
            buttonClass: "btn btn-danger"
        },

        "reject-license": {
            title: "Từ chối giao xe do GPLX",
            description:
                "Khách không đáp ứng điều kiện GPLX. Đơn sẽ bị hủy và không hoàn tiền.",
            buttonText: "Từ chối giao xe",
            buttonClass: "btn btn-danger"
        }
    };

    // 1. Mở modal từ nút ở bảng hoặc khung detail.
    document.querySelectorAll("[data-pickup-action]").forEach(button => {
        button.addEventListener("click", () => {
            const action = button.dataset.pickupAction;
            const rentalId = button.dataset.rentalId;
            const content = modalContents[action];

            if (!content || !/^[1-9]\d*$/.test(rentalId || "")) {
                return;
            }

            openingButton = button;
            submitting = false;

            // Lấy từ chính nút được click, không lấy từ detail đang mở.
            actionInput.value = action;
            rentalInput.value = rentalId;
            imageField.hidden = action !== "confirm";
            imageField.disabled = action !== "confirm";
            imageInput.disabled = action !== "confirm";
            imageInput.value = "";
            rejectField.hidden = action !== "reject-license";
            rejectField.disabled = action !== "reject-license";
            if (action === "confirm" && handoverRentalId !== rentalId) {
                imageField.querySelectorAll("textarea").forEach(field => { field.value = ""; });
                document.getElementById("handover-battery").value = button.dataset.batteryLevel || "";
                handoverRentalId = rentalId;
            }

            title.textContent = content.title;
            description.textContent = content.description;
            rentalLabel.textContent = `BBGX${rentalId}`;

            submitButton.textContent = content.buttonText;
            submitButton.className = content.buttonClass;
            submitButton.disabled = false;

            modal.showModal();
            cancelButton.focus();
        });
    });

    // 2. Đóng modal bằng Close hoặc Cancel.
    function closeModal() {
        if (!submitting) {
            modal.close();
        }
    }

    document.querySelectorAll("[data-close-modal]").forEach(button => {
        button.addEventListener("click", closeModal);
    });

    // 3. Click phần nền bên ngoài dialog để đóng.
    modal.addEventListener("click", event => {
        const bounds = modal.getBoundingClientRect();

        const outside =
            event.clientX < bounds.left ||
            event.clientX > bounds.right ||
            event.clientY < bounds.top ||
            event.clientY > bounds.bottom;

        if (event.target === modal && outside) {
            closeModal();
        }
    });

    // Escape được dialog hỗ trợ sẵn; chặn đóng trong lúc đang gửi.
    modal.addEventListener("cancel", event => {
        if (submitting) {
            event.preventDefault();
        }
    });

    modal.addEventListener("close", () => {
        actionInput.value = "";
        rentalInput.value = "";

        openingButton?.focus();
    });

    // 4. Chỉ gửi một lần khi bấm nút thực thi.
    form.addEventListener("submit", event => {
        const validAction = modalContents[actionInput.value];
        const validId = /^[1-9]\d*$/.test(rentalInput.value);

        if (submitting || !validAction || !validId) {
            event.preventDefault();
            return;
        }

        submitting = true;
        submitButton.disabled = true;
        submitButton.textContent = "Processing...";
    });

    // Khôi phục nút khi quay lại bằng Back của trình duyệt.
    window.addEventListener("pageshow", () => {
        submitting = false;
        submitButton.disabled = false;

        const content = modalContents[actionInput.value];

        if (content) {
            submitButton.textContent = content.buttonText;
        }
    });


})();
