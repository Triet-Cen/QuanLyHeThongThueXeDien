// customerdemo — tương tác nhỏ cho bản demo (lọc chip, tab, đếm ngược)
document.addEventListener("DOMContentLoaded", () => {
  // Chip lọc: <div class="chips" data-filter="#target"> + <button class="chip" data-value="">
  document.querySelectorAll(".chips[data-filter]").forEach(group => {
    const target = document.querySelector(group.dataset.filter);
    group.addEventListener("click", e => {
      const chip = e.target.closest(".chip");
      if (!chip) return;
      group.querySelectorAll(".chip").forEach(c => c.classList.toggle("active", c === chip));
      const v = chip.dataset.value;
      target.querySelectorAll("[data-type]").forEach(item => {
        item.hidden = v && item.dataset.type !== v;
      });
    });
  });

  // Sắp xếp theo giá: <select data-sort="#target">, item có data-price
  document.querySelectorAll("select[data-sort]").forEach(sel => {
    const target = document.querySelector(sel.dataset.sort);
    sel.addEventListener("change", () => {
      const items = [...target.children];
      if (sel.value === "asc") items.sort((a, b) => a.dataset.price - b.dataset.price);
      if (sel.value === "desc") items.sort((a, b) => b.dataset.price - a.dataset.price);
      if (sel.value === "default") items.sort((a, b) => a.dataset.order - b.dataset.order);
      items.forEach(i => target.appendChild(i));
    });
  });

  // Tab: <div class="tabs" data-tabs="#target"> + <button class="tab" data-value>
  document.querySelectorAll(".tabs[data-tabs]").forEach(group => {
    const target = document.querySelector(group.dataset.tabs);
    const apply = v => {
      let shown = 0;
      target.querySelectorAll("[data-status]").forEach(item => {
        item.hidden = v !== "all" && item.dataset.status !== v;
        if (!item.hidden) shown++;
      });
      const empty = target.querySelector(".empty");
      if (empty) empty.hidden = shown > 0;
    };
    group.addEventListener("click", e => {
      const tab = e.target.closest(".tab");
      if (!tab) return;
      group.querySelectorAll(".tab").forEach(t => t.classList.toggle("active", t === tab));
      apply(tab.dataset.value);
    });
    apply(group.querySelector(".tab.active").dataset.value);
  });

  // Đếm ngược giữ lịch: <strong data-countdown="900">
  document.querySelectorAll("[data-countdown]").forEach(el => {
    let s = Number(el.dataset.countdown);
    const tick = () => {
      const m = String(Math.floor(s / 60)).padStart(2, "0");
      const r = String(s % 60).padStart(2, "0");
      el.textContent = `${m}:${r}`;
      if (s-- <= 0) { clearInterval(t); el.textContent = "Hết hạn"; }
    };
    tick();
    const t = setInterval(tick, 1000);
  });
});

// Form trong bản demo: chuyển sang trang ghi ở action, không gửi dữ liệu
document.addEventListener("submit", e => {
  const action = e.target.getAttribute("action");
  e.preventDefault();
  if (action) location.href = action;
});
