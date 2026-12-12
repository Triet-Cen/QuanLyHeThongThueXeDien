// Bộ chọn lịch thuê. Giá trị gửi đi vẫn nằm ở 2 ô startAt/endAt; không có JS thì khách dùng thẳng 2 ô đó.
(() => {
    const MINUTE = 60000, DAY = 86400000, STEP = 5 * MINUTE, LEAD = 60 * MINUTE, ITEM = 40;
    const WEEKDAYS = ["Chủ nhật", "Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy"];
    // Khung giờ giao/nhận xe, tính bằng phút trong ngày; phải khớp RentalHours.java.
    const OPEN = [[7 * 60 + 30, 11 * 60 + 30], [13 * 60, 17 * 60]];
    const HOURS = ["07", "08", "09", "10", "11", "13", "14", "15", "16", "17"];
    const MINUTES = Array.from({ length: 12 }, (_, i) => String(i * 5).padStart(2, "0"));
    const p2 = n => String(n).padStart(2, "0");

    // Mọi mốc là mili giây của giờ Việt Nam, đọc bằng getUTC*, nên không phụ thuộc múi giờ máy khách.
    const vnNow = () => Date.now() + 7 * 60 * MINUTE;
    const dayOf = t => Math.floor(t / DAY) * DAY;
    const earliest = () => {
        const t = Math.ceil((vnNow() + LEAD) / STEP) * STEP, day = dayOf(t), minute = (t - day) / MINUTE;
        const shift = OPEN.find(([, close]) => minute <= close);
        return shift ? day + Math.max(minute, shift[0]) * MINUTE : day + DAY + OPEN[0][0] * MINUTE;
    };
    const minuteOf = time => Number(time.slice(0, 2)) * 60 + Number(time.slice(3));
    const nearestOpen = time => {
        const minute = minuteOf(time);
        const options = OPEN.map(([open, close]) => Math.max(open, Math.min(close, minute)));
        const best = Math.abs(options[0] - minute) < Math.abs(options[1] - minute) ? options[0] : options[1];
        return `${p2(Math.floor(best / 60))}:${p2(best % 60)}`;
    };
    const fmtDate = t => { const d = new Date(t); return `${p2(d.getUTCDate())}/${p2(d.getUTCMonth() + 1)}/${d.getUTCFullYear()}`; };
    const fmtTime = t => new Date(t).toISOString().slice(11, 16);
    const fmtFull = t => `${WEEKDAYS[new Date(t).getUTCDay()]}, ${fmtDate(t)} · ${fmtTime(t)}`;

    function wheelColumn(id, values, label, onPick) {
        const col = document.createElement("div");
        col.className = "rp-wheel";
        col.tabIndex = 0;
        col.setAttribute("role", "listbox");
        col.setAttribute("aria-label", label);
        col.innerHTML = values.map((v, i) => `<div class="rp-wheel-item" role="option" id="${id}-${i}">${v}</div>`).join("");
        const items = [...col.children];
        let index = 0, timer, dragY = null, dragTop = 0, dragged = false;

        const clamp = i => Math.max(0, Math.min(values.length - 1, i));
        const mark = () => {
            items.forEach((item, i) => item.setAttribute("aria-selected", String(i === index)));
            col.setAttribute("aria-activedescendant", items[index].id);
        };
        const go = (i, smooth) => {
            index = clamp(i);
            mark();
            col.scrollTo({ top: index * ITEM, behavior: smooth && !matchMedia("(prefers-reduced-motion: reduce)").matches ? "smooth" : "auto" });
        };

        col.addEventListener("scroll", () => {
            const i = clamp(Math.round(col.scrollTop / ITEM));
            if (i !== index) { index = i; mark(); }
            clearTimeout(timer);
            timer = setTimeout(() => { if (dragY === null) onPick(values[index]); }, 120);
        });
        // Một nấc chuột cuộn khoảng 100px, tức 2-3 số; đổi thành đúng một số. Touchpad vẫn cuộn tự nhiên.
        col.addEventListener("wheel", event => {
            if (event.ctrlKey || Math.abs(event.deltaY) < 50) return;
            event.preventDefault();
            go(index + Math.sign(event.deltaY));
        }, { passive: false });
        col.addEventListener("keydown", event => {
            const target = { ArrowDown: index + 1, ArrowUp: index - 1, Home: 0, End: values.length - 1 }[event.key];
            if (target === undefined) return;
            event.preventDefault();
            go(target);
        });
        col.addEventListener("click", event => {
            const i = items.indexOf(event.target);
            if (i >= 0 && !dragged) go(i, true);
        });
        col.addEventListener("pointerdown", event => {
            dragged = false;
            if (event.pointerType !== "mouse" || event.button !== 0) return;
            dragY = event.clientY;
            dragTop = col.scrollTop;
        });
        window.addEventListener("pointermove", event => {
            if (dragY === null) return;
            if (Math.abs(event.clientY - dragY) > 4) { dragged = true; col.classList.add("is-dragging"); }
            if (dragged) col.scrollTop = dragTop - (event.clientY - dragY);
        });
        const endDrag = () => {
            if (dragY === null) return;
            dragY = null;
            if (!dragged) return;
            go(Math.round(col.scrollTop / ITEM));
            col.classList.remove("is-dragging");
            onPick(values[index]);
        };
        window.addEventListener("pointerup", endDrag);
        window.addEventListener("pointercancel", endDrag);
        mark();
        return { el: col, set: value => go(values.indexOf(value)) };
    }

    function init(form) {
        const inputs = [form.elements.startAt, form.elements.endAt];
        const fields = inputs.map(input => input.closest(".field, .search-field"));
        const days = [null, null];
        const times = ["08:00", "08:00"];
        let month = null;

        const root = document.createElement("div");
        root.className = "rp";
        root.setAttribute("role", "group");
        root.setAttribute("aria-label", "Chọn lịch nhận và trả xe");
        root.innerHTML = `
            <div class="rp-layout">
                <div class="rp-calendar">
                    <div class="rp-nav">
                        <button type="button" data-rp-nav="-1" aria-label="Tháng trước">‹</button>
                        <button type="button" data-rp-nav="1" aria-label="Tháng sau">›</button>
                    </div>
                    <div class="rp-months"></div>
                    <p class="rp-hint" role="status"></p>
                </div>
                <div class="rp-side">
                    <div class="rp-times">
                        <div><p class="rp-label">Giờ nhận xe</p><div class="rp-wheels"></div></div>
                        <div><p class="rp-label">Giờ trả xe</p><div class="rp-wheels"></div></div>
                    </div>
                    <p class="rp-note">Trạm giao và nhận xe từ 07:30 đến 11:30 và từ 13:00 đến 17:00.</p>
                    <div class="rp-summary" role="status" tabindex="-1"></div>
                </div>
            </div>`;
        const months = root.querySelector(".rp-months");
        const hint = root.querySelector(".rp-hint");
        const summary = root.querySelector(".rp-summary");
        const previous = root.querySelector('[data-rp-nav="-1"]');

        const at = leg => days[leg] === null ? null : days[leg] + minuteOf(times[leg]) * MINUTE;
        const error = () => {
            const start = at(0), end = at(1);
            if (start === null || end === null) return "Vui lòng chọn đủ ngày nhận và ngày trả xe.";
            if (start < earliest()) return `Giờ nhận xe sớm nhất là ${fmtTime(earliest())} ngày ${fmtDate(earliest())}.`;
            return end <= start ? "Giờ trả xe phải sau giờ nhận xe." : "";
        };

        const wheels = [...root.querySelectorAll(".rp-wheels")].map((box, leg) => {
            const name = leg ? "trả xe" : "nhận xe";
            const pick = (from, to) => value => {
                const time = times[leg].slice(0, from) + value + times[leg].slice(to);
                if (time === times[leg]) return;
                times[leg] = time;
                changed();
            };
            const hour = wheelColumn(`rp-hour-${leg}`, HOURS, `Giờ ${name}`, pick(0, 2));
            const minute = wheelColumn(`rp-minute-${leg}`, MINUTES, `Phút ${name}`, pick(3, 5));
            const colon = document.createElement("span");
            colon.className = "rp-colon";
            colon.textContent = ":";
            box.append(hour.el, colon, minute.el);
            return () => { hour.set(times[leg].slice(0, 2)); minute.set(times[leg].slice(3)); };
        });

        function monthHtml(offset) {
            const first = new Date(month);
            first.setUTCMonth(first.getUTCMonth() + offset);
            const year = first.getUTCFullYear(), m = first.getUTCMonth();
            const count = new Date(Date.UTC(year, m + 1, 0)).getUTCDate();
            const minDay = dayOf(earliest()), today = dayOf(vnNow());
            let html = ["T2", "T3", "T4", "T5", "T6", "T7", "CN"].map(w => `<span class="rp-weekday" aria-hidden="true">${w}</span>`).join("");
            html += "<span></span>".repeat((first.getUTCDay() + 6) % 7);
            for (let i = 1; i <= count; i++) {
                const day = Date.UTC(year, m, i);
                const isStart = day === days[0], isEnd = day === days[1];
                const classes = ["rp-day", day === today && "is-today", isStart && "is-start", isEnd && "is-end",
                    isStart && days[1] === null && "is-end",
                    days[0] !== null && days[1] !== null && day > days[0] && day < days[1] && "is-between"].filter(Boolean).join(" ");
                const role = isStart && isEnd ? ", ngày nhận và trả xe" : isStart ? ", ngày nhận xe" : isEnd ? ", ngày trả xe" : "";
                html += `<button type="button" class="${classes}" data-rp-day="${day}" aria-pressed="${isStart || isEnd}"
                    aria-label="${WEEKDAYS[new Date(day).getUTCDay()]} ${fmtDate(day)}${role}" ${day < minDay ? "disabled" : ""}>${i}</button>`;
            }
            return `<div class="rp-month"><p class="rp-month-title">Tháng ${m + 1}, ${year}</p><div class="rp-grid">${html}</div></div>`;
        }

        function render() {
            const first = earliest(), start = at(0), end = at(1), message = error();
            months.innerHTML = monthHtml(0) + monthHtml(1);
            previous.disabled = month <= dayOf(first);
            hint.textContent = days[0] === null ? "Bấm chọn ngày nhận xe."
                : days[1] === null ? "Bấm chọn ngày trả xe."
                : "Bấm ngày khác để chọn lại.";
            if (days[0] === dayOf(first)) hint.textContent += ` Ngày này nhận xe sớm nhất lúc ${fmtTime(first)}.`;

            const line = (label, t) => `<dt>${label}</dt><dd>${t === null ? "Chưa chọn" : fmtFull(t)}</dd>`;
            let result = "";
            if (start !== null && end !== null) {
                const span = end - start;
                result = message ? `<p class="rp-error">${message}</p>`
                    : `<p class="rp-days"><span>Số ngày tính thuê</span><strong>${Math.ceil(span / DAY)} ngày</strong></p>`
                        + (span % DAY ? `<p class="rp-note">Làm tròn lên theo mỗi 24 giờ.</p>` : "");
            }
            summary.innerHTML = `<dl>${line("Nhận xe", start)}${line("Trả xe", end)}</dl>${result}`;
        }

        function setTime(leg, time) {
            if (time === times[leg]) return;
            times[leg] = time;
            wheels[leg]();
        }

        function changed() {
            const first = earliest();
            times.forEach((time, leg) => setTime(leg, nearestOpen(time)));
            if (days[0] === dayOf(first) && at(0) < first) setTime(0, fmtTime(first));
            write();
        }

        function write() {
            inputs.forEach((input, leg) => {
                const t = at(leg);
                input.value = t === null ? "" : new Date(t).toISOString().slice(0, 16);
                input.dispatchEvent(new Event("input", { bubbles: true }));
            });
            render();
        }

        function read() {
            inputs.forEach((input, leg) => {
                const t = input.value ? Math.floor(Date.parse(`${input.value.slice(0, 16)}Z`) / STEP) * STEP : NaN;
                days[leg] = Number.isNaN(t) ? null : dayOf(t);
                if (!Number.isNaN(t)) times[leg] = nearestOpen(fmtTime(t));
                wheels[leg]();
            });
            const shown = new Date(Math.max(days[0] ?? 0, earliest()));
            month = Date.UTC(shown.getUTCFullYear(), shown.getUTCMonth(), 1);
            write();
        }

        root.addEventListener("click", event => {
            const nav = event.target.closest("[data-rp-nav]");
            if (nav) {
                const shown = new Date(month);
                month = shown.setUTCMonth(shown.getUTCMonth() + Number(nav.dataset.rpNav));
                return render();
            }
            const button = event.target.closest("[data-rp-day]");
            if (!button) return;
            const day = Number(button.dataset.rpDay);
            if (days[0] === null || days[1] !== null || day < days[0]) { days[0] = day; days[1] = null; }
            else days[1] = day;
            changed();
            root.querySelector(`[data-rp-day="${day}"]`).focus({ preventScroll: true });
        });
        form.addEventListener("submit", event => {
            const message = error();
            if (!message) return;
            event.preventDefault();
            render();
            if (!summary.querySelector(".rp-error")) summary.insertAdjacentHTML("beforeend", `<p class="rp-error">${message}</p>`);
            summary.focus();
        });

        fields[0].before(root);
        read();
        // Ô bị ẩn mà còn required thì trình duyệt chặn gửi form nhưng không hiện được lý do.
        inputs.forEach(input => { input.required = false; });
        fields.forEach(field => { field.hidden = true; });
        // Trình duyệt khôi phục giá trị ô khi bấm Quay lại, sau lúc script này chạy.
        window.addEventListener("pageshow", read);
    }

    document.querySelectorAll("form").forEach(form => {
        if (form.elements.startAt && form.elements.endAt) init(form);
    });
})();
