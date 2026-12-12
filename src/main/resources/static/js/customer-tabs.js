// Tab lọc: <div class="tabs" data-tabs="#target"> + <button class="tab" data-value>.
// Mỗi thẻ con có một phần tử [data-status] (badge trạng thái); ".empty" hiện khi tab không có thẻ nào.
document.querySelectorAll(".tabs[data-tabs]").forEach(group => {
  const target = document.querySelector(group.dataset.tabs);
  const items = [...target.querySelectorAll(":scope > .booking")];
  const statusOf = item => item.querySelector("[data-status]")?.dataset.status;
  const empty = target.querySelector(".empty");

  group.querySelectorAll(".tab").forEach(tab => {
    const v = tab.dataset.value;
    const n = v === "all" ? items.length : items.filter(i => statusOf(i) === v).length;
    const count = tab.querySelector(".count");
    if (count) { count.textContent = n; count.hidden = n === 0; }
  });

  const apply = v => {
    let shown = 0;
    items.forEach(item => {
      item.hidden = v !== "all" && statusOf(item) !== v;
      if (!item.hidden) shown++;
    });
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
