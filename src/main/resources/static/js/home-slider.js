// Slideshow banner: <div data-slider data-interval="5000"> chứa .slide và .dot
document.querySelectorAll("[data-slider]").forEach(box => {
  const slides = [...box.querySelectorAll(".slide")];
  const dots = [...box.querySelectorAll(".dot")];
  if (slides.length < 2) return;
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
  const start = () => { clearInterval(timer); timer = setInterval(() => show(i + 1), wait); };
  dots.forEach((d, k) => d.addEventListener("click", () => { show(k); start(); }));
  box.addEventListener("mouseenter", () => clearInterval(timer));
  box.addEventListener("mouseleave", start);
  start();
});
