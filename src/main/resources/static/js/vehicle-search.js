(() => {
    const form = document.querySelector(".home-page .vehicle-search-form");
    if (!form) return;

    const category = form.querySelector("#categoryId");
    const model = form.querySelector("#modelId");
    if (!category || !model) return;

    function filterModels(resetInvalidSelection) {
        for (const option of model.options) {
            if (!option.value) continue;
            const allowed = !category.value || option.dataset.category === category.value;
            option.hidden = !allowed;
            option.disabled = !allowed;
        }

        // Preserve submitted criteria on initial render, including server errors.
        // Clear an incompatible model only when the user changes category.
        if (resetInvalidSelection && model.selectedOptions[0]?.disabled) {
            model.value = "";
        }
    }

    category.addEventListener("change", () => filterModels(true));
    window.addEventListener("pageshow", () => filterModels(false));
    filterModels(false);
})();

// Catalogue filters affect only the displayed cards, not rental search criteria.
(() => {
    const catalogue = document.querySelector(".ev-home #vehicle-list");
    if (!catalogue) return;

    const filters = catalogue.querySelector(".ev-vehicle-filters");
    if (!filters) return;

    const buttons = filters.querySelectorAll("[data-vehicle-category]");
    const cards = catalogue.querySelectorAll(".vehicle-card[data-category-id]");
    const status = catalogue.querySelector(".ev-catalog-status");
    const empty = catalogue.querySelector(".ev-filter-empty");
    const itemLabel = catalogue.dataset.itemLabel || "mẫu xe điện";

    function filterCards(categoryId) {
        let visible = 0;
        for (const card of cards) {
            card.hidden = Boolean(categoryId) && card.dataset.categoryId !== categoryId;
            if (!card.hidden) visible++;
        }
        for (const button of buttons) {
            const active = button.dataset.vehicleCategory === categoryId;
            button.classList.toggle("is-active", active);
            button.setAttribute("aria-pressed", String(active));
        }
        if (status) status.textContent = `${visible} ${itemLabel}`;
        if (empty) empty.hidden = visible > 0;
    }

    for (const button of buttons) {
        button.addEventListener("click", () => filterCards(button.dataset.vehicleCategory));
    }
    window.addEventListener("pageshow", () => filterCards(""));
    filterCards("");
    filters.hidden = false;
})();
