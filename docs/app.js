const reveal = new IntersectionObserver(entries => {
  for (const entry of entries) {
    if (!entry.isIntersecting) continue;
    entry.target.classList.add("in");
    reveal.unobserve(entry.target);
  }
}, { threshold: 0.1 });
document.querySelectorAll(".reveal").forEach(element => reveal.observe(element));

const words = new IntersectionObserver(entries => {
  for (const entry of entries) {
    const past = entry.boundingClientRect.top < window.innerHeight * 0.65;
    entry.target.classList.toggle("on", entry.isIntersecting || past);
  }
}, { rootMargin: "0px 0px -35% 0px", threshold: 1 });
document.querySelectorAll(".w").forEach((word, index) => {
  word.style.transitionDelay = `${index * 60}ms`;
  words.observe(word);
});

const tabs = [...document.querySelectorAll('[role="tab"]')];
function select(tab) {
  for (const other of tabs) {
    const active = other === tab;
    other.setAttribute("aria-selected", active);
    other.tabIndex = active ? 0 : -1;
    document.getElementById(other.getAttribute("aria-controls")).classList.toggle("active", active);
  }
}
tabs.forEach((tab, index) => {
  tab.addEventListener("click", () => select(tab));
  tab.addEventListener("keydown", event => {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key];
    if (!step) return;
    const next = tabs[(index + step + tabs.length) % tabs.length];
    select(next);
    next.focus();
  });
});

const menu = document.querySelector(".menu");
const overlay = document.getElementById("overlay");
function setMenu(open) {
  menu.setAttribute("aria-expanded", open);
  overlay.classList.toggle("open", open);
  document.body.style.overflow = open ? "hidden" : "";
}
menu.addEventListener("click", () => setMenu(menu.getAttribute("aria-expanded") !== "true"));
overlay.addEventListener("click", () => setMenu(false));
document.addEventListener("keydown", event => { if (event.key === "Escape") setMenu(false); });

document.querySelectorAll(".copy").forEach(button => {
  const label = button.querySelector("span");
  button.addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(button.closest(".code").querySelector("code").textContent);
      label.textContent = "Copied";
    } catch {
      label.textContent = "Copy failed";
    }
    setTimeout(() => { label.textContent = "Copy"; }, 2000);
  });
});
