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

// Slideshow banner: <div data-slider data-interval="5000"> chứa .slide và .dot
document.querySelectorAll("[data-slider]").forEach(box => {
  const slides = [...box.querySelectorAll(".slide")];
  const dots = [...box.querySelectorAll(".dot")];
  const wait = Number(box.dataset.interval) || 5000;
  let i = 0, timer;
  const show = n => {
    if (n === i) return;
    slides[i].classList.remove("active");
    slides[i].classList.add("leaving");
    const old = slides[i];
    setTimeout(() => old.classList.remove("leaving"), 800);
    i = (n + slides.length) % slides.length;
    slides[i].classList.add("active");
    dots.forEach((d, k) => d.classList.toggle("active", k === i));
  };
  const start = () => { clearInterval(timer); timer = setInterval(() => show((i + 1) % slides.length), wait); };
  dots.forEach((d, k) => d.addEventListener("click", () => { show(k); start(); }));
  box.addEventListener("mouseenter", () => clearInterval(timer));
  box.addEventListener("mouseleave", start);
  start();
});
// Mẫu chọn lịch nhận/trả xe (chon-lich.html). Ngày hiển thị dd/MM/yyyy, giờ bước 30 phút, không có giây.
(() => {
  if (!document.getElementById("mau-a")) return;
  const WD = ["CN", "T2", "T3", "T4", "T5", "T6", "T7"];
  const WD_LONG = ["Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy"];
  const MONTH = m => `Tháng ${m + 1}`;
  const p2 = n => String(n).padStart(2, "0");
  const dOnly = d => new Date(d.getFullYear(), d.getMonth(), d.getDate());
  const same = (a, b) => a && b && a.getTime() === b.getTime();
  const addDays = (d, n) => new Date(d.getFullYear(), d.getMonth(), d.getDate() + n);
  const fmtDate = d => `${p2(d.getDate())}/${p2(d.getMonth() + 1)}/${d.getFullYear()}`;
  const fmtFull = d => `${WD_LONG[d.getDay()]}, ${fmtDate(d)} · ${p2(d.getHours())}:${p2(d.getMinutes())}`;
  const iso = d => `${d.getFullYear()}-${p2(d.getMonth() + 1)}-${p2(d.getDate())}T${p2(d.getHours())}:${p2(d.getMinutes())}`;
  const at = (day, hhmm) => { const [h, m] = hhmm.split(":").map(Number); return new Date(day.getFullYear(), day.getMonth(), day.getDate(), h, m); };
  // Khung giờ trạm nhận/trả xe: 07:30–11:30 và 13:00–17:00
  const OPEN = [["07:30", "11:30"], ["13:00", "17:00"]];
  const inOpen = t => OPEN.some(([a, b]) => t >= a && t <= b);
  const TIMES = []; for (let h = 7; h <= 17; h++) for (const mm of ["00", "30"]) { const t = `${p2(h)}:${mm}`; if (inOpen(t)) TIMES.push(t); }
  // Đưa giờ ngoài khung về mốc gần nhất trong khung
  const clampTime = t => {
    if (inOpen(t)) return t;
    if (t < OPEN[0][0]) return OPEN[0][0];
    if (t > OPEN[0][1] && t < OPEN[1][0]) return t < "12:15" ? OPEN[0][1] : OPEN[1][0];
    return OPEN[1][1];
  };
  const now = new Date();
  const today = dOnly(now);
  // Giờ sớm nhất còn chọn được hôm nay: làm tròn lên mốc 30 phút, cộng thêm 1 tiếng chuẩn bị xe
  const earliest = new Date(Math.ceil((now.getTime() + 60 * 60000) / 1800000) * 1800000);
  const timeOk = (day, t) => at(day, t) >= earliest;
  const firstTime = day => TIMES.find(t => timeOk(day, t)) || null;

  function summary(start, end) {
    if (!start || !end) return `<p class="muted">Chọn đủ ngày giờ nhận và trả để xem số ngày thuê.</p>`;
    const legs = `<div class="leg"><span>Nhận xe</span><b>${fmtFull(start)}</b><span>Trả xe</span><b>${fmtFull(end)}</b></div>`;
    if (start < earliest) return legs + `<p class="err" style="margin-top:10px">Giờ nhận phải sau ${p2(earliest.getHours())}:${p2(earliest.getMinutes())} hôm nay.</p>`;
    if (end <= start) return legs + `<p class="err" style="margin-top:10px">Giờ trả phải sau giờ nhận.</p>`;
    const hm = d => `${p2(d.getHours())}:${p2(d.getMinutes())}`;
    if (!inOpen(hm(start)) || !inOpen(hm(end))) return legs + `<p class="err" style="margin-top:10px">Trạm chỉ giao và nhận xe 07:30–11:30 và 13:00–17:00.</p>`;
    const hours = (end - start) / 3600000;
    const days = Math.ceil(hours / 24);
    const extra = hours % 24 ? ` <span class="muted small">(${Math.round(hours)} giờ, làm tròn lên)</span>` : "";
    return legs + `<div class="days"><span>Số ngày tính thuê</span><span>${days} ngày${extra}</span></div>`;
  }

  function monthGrid(y, m, cls) {
    const first = new Date(y, m, 1);
    const lead = (first.getDay() + 6) % 7; // tuần bắt đầu từ Thứ Hai
    const count = new Date(y, m + 1, 0).getDate();
    let html = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"].map(w => `<span class="wd">${w}</span>`).join("");
    html += "<span></span>".repeat(lead);
    for (let i = 1; i <= count; i++) {
      const d = new Date(y, m, i);
      const off = d < today || !firstTime(d) && same(d, today);
      html += `<button type="button" class="day ${same(d, today) ? "today" : ""} ${cls(d)}" data-day="${d.getTime()}" ${off ? "disabled" : ""} aria-label="${WD_LONG[d.getDay()]} ${fmtDate(d)}">${i}</button>`;
    }
    return `<div class="cal-grid">${html}</div>`;
  }
  const timeChips = (list, sel, day) => list.map(t => `<button type="button" class="chip ${t === sel ? "active" : ""}" data-t="${t}" ${day && !timeOk(day, t) ? "disabled" : ""}>${t}</button>`).join("");

  /* ---------- Mẫu A ---------- */
  const A = { start: addDays(today, 1), end: addDays(today, 3), off: 0, t1: "08:00", t2: "08:00" };
  function renderA() {
    const base = new Date(today.getFullYear(), today.getMonth() + A.off, 1);
    const cls = d => {
      if (same(d, A.start) && same(d, A.end)) return "start end";
      if (same(d, A.start)) return A.end ? "start" : "only start";
      if (same(d, A.end)) return "end";
      return A.start && A.end && d > A.start && d < A.end ? "in-range" : "";
    };
    document.getElementById("a-cal").innerHTML = [0, 1].map(k => {
      const mm = new Date(base.getFullYear(), base.getMonth() + k, 1);
      return `<div class="cal"><h3>${MONTH(mm.getMonth())}, ${mm.getFullYear()}</h3>${monthGrid(mm.getFullYear(), mm.getMonth(), cls)}</div>`;
    }).join("");
    document.querySelector('[data-a-nav="-1"]').disabled = A.off <= 0;
    document.getElementById("a-hint").textContent = !A.start ? "Bấm chọn ngày nhận xe." : !A.end ? "Bấm chọn ngày trả xe." : "Bấm ngày khác để chọn lại.";
    A.w1.set(A.t1); A.w2.set(A.t2);
    const s = A.start && at(A.start, A.t1), e = A.end && at(A.end, A.t2);
    document.getElementById("a-sum").innerHTML = summary(s, e);
  }
  // Bánh xe giờ/phút: vuốt (cảm ứng), lăn chuột, kéo chuột, phím mũi tên hoặc bấm vào số
  function wheelCol(values, label, onPick) {
    const ITEM = 40;
    const col = document.createElement("div");
    col.className = "wheel"; col.tabIndex = 0; col.setAttribute("role", "listbox"); col.setAttribute("aria-label", label);
    col.innerHTML = `<div class="wheel-pad"></div>${values.map(v => `<div class="wheel-item" data-v="${v}">${v}</div>`).join("")}<div class="wheel-pad"></div>`;
    let idx = 0, timer;
    const mark = () => col.querySelectorAll(".wheel-item").forEach((it, k) => { it.classList.toggle("on", k === idx); it.setAttribute("aria-selected", k === idx); });
    const go = (k, smooth) => { idx = Math.max(0, Math.min(values.length - 1, k)); col.scrollTo({ top: idx * ITEM, behavior: smooth ? "smooth" : "auto" }); mark(); };
    col.addEventListener("scroll", () => {
      const k = Math.round(col.scrollTop / ITEM);
      if (k !== idx) { idx = Math.max(0, Math.min(values.length - 1, k)); mark(); }
      clearTimeout(timer); timer = setTimeout(() => onPick(values[idx]), 120);
    });
    col.addEventListener("click", e => { const it = e.target.closest(".wheel-item"); if (it) go(values.indexOf(it.dataset.v), true); });
    col.addEventListener("keydown", e => { if (e.key === "ArrowDown" || e.key === "ArrowUp") { e.preventDefault(); go(idx + (e.key === "ArrowDown" ? 1 : -1), true); } });
    // Kéo bằng chuột trên máy tính
    let dragY = null, startTop = 0;
    col.addEventListener("pointerdown", e => { if (e.pointerType !== "mouse") return; dragY = e.clientY; startTop = col.scrollTop; col.classList.add("drag"); });
    window.addEventListener("pointermove", e => { if (dragY !== null) col.scrollTop = startTop - (e.clientY - dragY); });
    window.addEventListener("pointerup", () => { if (dragY === null) return; dragY = null; col.classList.remove("drag"); go(Math.round(col.scrollTop / ITEM), true); });
    return { el: col, set: v => { const k = values.indexOf(v); if (k >= 0 && k !== idx) go(k, false); else if (k >= 0) mark(); }, get: () => values[idx] };
  }
  const HOURS = ["07", "08", "09", "10", "11", "13", "14", "15", "16", "17"];
  const MINS = []; for (let m = 0; m < 60; m += 5) MINS.push(p2(m));
  function timeWheel(host, label, get, put) {
    const box = document.getElementById(host);
    let h = get().slice(0, 2), m = get().slice(3);
    const fix = () => { const t = clampTime(`${h}:${m}`); if (t !== `${h}:${m}`) { h = t.slice(0, 2); m = t.slice(3); hw.set(h); mw.set(m); } put(`${h}:${m}`); };
    const hw = wheelCol(HOURS, `Giờ ${label}`, v => { h = v; fix(); });
    const mw = wheelCol(MINS, `Phút ${label}`, v => { m = v; fix(); });
    box.append(hw.el, Object.assign(document.createElement("span"), { className: "wheel-colon", textContent: ":" }), mw.el);
    requestAnimationFrame(() => { hw.set(h); mw.set(m); });
    return { set: v => { h = v.slice(0, 2); m = v.slice(3); hw.set(h); mw.set(m); } };
  }
  A.w1 = timeWheel("a-t1", "nhận xe", () => A.t1, v => { if (v !== A.t1) { A.t1 = v; renderA(); } });
  A.w2 = timeWheel("a-t2", "trả xe", () => A.t2, v => { if (v !== A.t2) { A.t2 = v; renderA(); } });

  document.getElementById("mau-a").addEventListener("click", ev => {
    const nav = ev.target.closest("[data-a-nav]");
    if (nav) { A.off = Math.max(0, A.off + Number(nav.dataset.aNav)); return renderA(); }
    const day = ev.target.closest(".day");
    if (day && !day.disabled) {
      const d = new Date(Number(day.dataset.day));
      if (!A.start || A.end || d < A.start) { A.start = d; A.end = null; } else { A.end = d; }
      return renderA();
    }
  });
  renderA();

  /* ---------- Mẫu B ---------- */
  const B_TIMES = ["07:30", "08:00", "09:00", "10:00", "11:00", "13:00", "14:00", "15:00", "16:00", "17:00"];
  const B = { day: addDays(today, 1), t: "08:00", n: 2 };
  function renderB() {
    let html = "";
    for (let i = 0; i < 14; i++) {
      const d = addDays(today, i);
      if (!firstTime(d)) continue;
      const top = i === 0 ? "Hôm nay" : i === 1 ? "Ngày mai" : WD[d.getDay()];
      html += `<button type="button" class="day-card ${same(d, B.day) ? "active" : ""}" data-bday="${d.getTime()}"><span>${top}</span><strong>${p2(d.getDate())}/${p2(d.getMonth() + 1)}</strong></button>`;
    }
    document.getElementById("b-days").innerHTML = html;
    if (!timeOk(B.day, B.t)) B.t = B_TIMES.find(t => timeOk(B.day, t)) || B.t;
    document.getElementById("b-times").innerHTML = timeChips(B_TIMES, B.t, B.day);
    document.getElementById("b-n").textContent = B.n;
    document.querySelector('[data-b-days="-1"]').disabled = B.n <= 1;
    document.querySelectorAll("[data-b-preset]").forEach(c => c.classList.toggle("active", Number(c.dataset.bPreset) === B.n));
    const s = at(B.day, B.t);
    document.getElementById("b-sum").innerHTML = summary(s, new Date(s.getTime() + B.n * 86400000));
  }
  document.getElementById("mau-b").addEventListener("click", ev => {
    const d = ev.target.closest("[data-bday]"); if (d) { B.day = new Date(Number(d.dataset.bday)); return renderB(); }
    const t = ev.target.closest("[data-t]"); if (t && !t.disabled) { B.t = t.dataset.t; return renderB(); }
    const st = ev.target.closest("[data-b-days]"); if (st) { B.n = Math.min(30, Math.max(1, B.n + Number(st.dataset.bDays))); return renderB(); }
    const pr = ev.target.closest("[data-b-preset]"); if (pr) { B.n = Number(pr.dataset.bPreset); renderB(); }
  });
  renderB();

  /* ---------- Mẫu C ---------- */
  const C = [{ day: addDays(today, 1), t: "08:00", off: 0 }, { day: addDays(today, 3), t: "08:00", off: 0 }];
  const fields = [...document.querySelectorAll(".c-field")];
  function renderC() {
    fields.forEach((f, i) => {
      f.querySelector(".c-val").textContent = C[i].day ? fmtFull(at(C[i].day, C[i].t)) : "Chọn ngày giờ";
      const pop = f.querySelector(".pop");
      if (pop.hidden) return;
      const base = new Date(today.getFullYear(), today.getMonth() + C[i].off, 1);
      const minDay = i === 1 && C[0].day ? C[0].day : today;
      const cls = d => (same(d, C[i].day) ? "sel" : "") + (d < minDay ? " before" : "");
      const opts = TIMES.map(t => `<option ${t === C[i].t ? "selected" : ""} ${i === 0 && C[0].day && !timeOk(C[0].day, t) ? "disabled" : ""}>${t}</option>`).join("");
      pop.innerHTML = `<div class="cal-head"><button type="button" class="icon-btn" data-c-nav="-1" ${C[i].off <= 0 ? "disabled" : ""} aria-label="Tháng trước">‹</button><h3>${MONTH(base.getMonth())}, ${base.getFullYear()}</h3><button type="button" class="icon-btn" data-c-nav="1" aria-label="Tháng sau">›</button></div>
        ${monthGrid(base.getFullYear(), base.getMonth(), cls)}
        <div class="pop-time"><span class="lbl" style="margin:0">Giờ</span><select class="input">${opts}</select><button type="button" class="btn btn-primary btn-sm" data-c-ok>Xong</button></div>`;
      pop.querySelectorAll(".day.before").forEach(b => (b.disabled = true));
    });
    document.getElementById("c-sum").innerHTML = summary(C[0].day && at(C[0].day, C[0].t), C[1].day && at(C[1].day, C[1].t));
  }
  const openC = i => { fields.forEach((f, k) => { f.classList.toggle("open", k === i); f.querySelector(".pop").hidden = k !== i; }); renderC(); };
  fields.forEach((f, i) => {
    f.querySelector(".c-input").addEventListener("click", () => openC(f.classList.contains("open") ? -1 : i));
    f.querySelector(".pop").addEventListener("click", ev => {
      ev.stopPropagation();
      const nav = ev.target.closest("[data-c-nav]"); if (nav) { C[i].off = Math.max(0, C[i].off + Number(nav.dataset.cNav)); return renderC(); }
      const day = ev.target.closest(".day");
      if (day && !day.disabled) {
        C[i].day = new Date(Number(day.dataset.day));
        if (i === 0) {
          if (!timeOk(C[0].day, C[0].t)) C[0].t = firstTime(C[0].day);
          if (!C[1].day || C[1].day <= C[0].day) { C[1].day = addDays(C[0].day, 1); C[1].t = C[0].t; }
        }
        return renderC();
      }
      if (ev.target.closest("[data-c-ok]")) return openC(i === 0 ? 1 : -1);
    });
    f.querySelector(".pop").addEventListener("change", ev => { if (ev.target.tagName === "SELECT") { C[i].t = ev.target.value; renderC(); } });
  });
  document.addEventListener("click", ev => { if (!ev.target.closest(".c-field")) openC(-1); });
  document.addEventListener("keydown", ev => { if (ev.key === "Escape") openC(-1); });
  renderC();
})();

// Trang xác nhận đặt xe (xac-nhan.html) + thông báo ở trang thanh toán
(() => {
  const page = document.getElementById("confirm-btn");
  if (page) {
    const RENT = 2200000, fmt = n => n.toLocaleString("vi-VN").replace(/,/g, ".") + "đ";
    let state = "ok";
    const apply = () => {
      document.querySelectorAll("[data-show]").forEach(el => (el.hidden = el.dataset.show !== state));
      const disc = state === "coupon" ? RENT * 0.1 : 0;
      document.getElementById("discount").textContent = disc ? "−" + fmt(disc) : "0đ";
      document.getElementById("total").textContent = fmt(RENT - disc);
      document.getElementById("modal-total").textContent = fmt(RENT - disc);
      document.getElementById("mb-total").textContent = fmt(RENT - disc);
      document.getElementById("mb-confirm").disabled = state === "license";
      document.getElementById("coupon-form").hidden = state === "coupon";
      page.disabled = state === "license";
      page.textContent = state === "license" ? "Cần xác minh GPLX để đặt xe" : "Xác nhận đặt xe";
      document.querySelectorAll("[data-state]").forEach(c => c.classList.toggle("active", c.dataset.state === state));
    };
    document.querySelector(".demo-states").addEventListener("click", e => { const c = e.target.closest("[data-state]"); if (c) { state = c.dataset.state; apply(); } });
    document.getElementById("coupon-form").addEventListener("submit", e => { e.preventDefault(); e.stopPropagation(); if (document.getElementById("coupon-input").value.trim()) { state = "coupon"; apply(); } });
    document.querySelector("[data-remove-coupon]").addEventListener("click", () => { state = "ok"; apply(); });

    const modal = document.getElementById("confirm-modal");
    const close = () => (modal.hidden = true);
    const open = () => { modal.hidden = false; document.getElementById("modal-ok").focus(); };
    page.addEventListener("click", open);
    document.getElementById("mb-confirm").addEventListener("click", open);
    modal.addEventListener("click", e => { if (e.target === modal || e.target.closest("[data-close]")) close(); });
    document.addEventListener("keydown", e => { if (e.key === "Escape") close(); });
    document.getElementById("modal-ok").addEventListener("click", e => {
      const b = e.currentTarget; b.disabled = true;
      b.querySelector(".spinner").hidden = false; b.querySelector(".lbl-ok").textContent = "Đang giữ lịch…";
      setTimeout(() => { location.href = "dat-xe.html#moi-dat"; }, 900);
    });
    apply();
  }
  if (location.hash === "#moi-dat" && document.querySelector("[data-countdown]")) {
    const t = document.createElement("div");
    t.className = "toast"; t.setAttribute("role", "status");
    t.innerHTML = "<b>✓</b> Đã giữ lịch xe cho bạn. Thanh toán trong 15 phút để hoàn tất.";
    document.body.appendChild(t);
    setTimeout(() => t.remove(), 4500);
  }
})();
