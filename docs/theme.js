/* Runs before the first paint: the saved theme, or the system one until the visitor chooses. */
(() => {
  const KEY = "pulsios-theme";
  const root = document.documentElement;
  const system = matchMedia("(prefers-color-scheme: light)");
  const COLORS = { dark: "#160F18", light: "#F2F3F8" };
  const read = () => {
    try {
      const value = localStorage.getItem(KEY);
      return value === "light" || value === "dark" ? value : null;
    } catch {
      return null;
    }
  };
  let chosen = read();

  function label() {
    const text = `Switch to ${root.dataset.theme === "dark" ? "light" : "dark"} theme`;
    for (const button of document.querySelectorAll(".mode")) {
      button.setAttribute("aria-label", text);
      button.title = text;
    }
  }
  function apply() {
    const theme = chosen || (system.matches ? "light" : "dark");
    root.dataset.theme = theme;
    for (const meta of document.querySelectorAll('meta[name="theme-color"]')) meta.content = COLORS[theme];
    label();
    document.dispatchEvent(new CustomEvent("themechange", { detail: theme }));
  }

  document.addEventListener("click", event => {
    if (!event.target.closest(".mode")) return;
    chosen = root.dataset.theme === "dark" ? "light" : "dark";
    try { localStorage.setItem(KEY, chosen); } catch { /* the choice then lasts for this visit */ }
    apply();
  });
  document.addEventListener("DOMContentLoaded", label);
  system.addEventListener("change", apply);
  addEventListener("storage", event => {
    if (event.key !== KEY && event.key !== null) return;
    chosen = read();
    apply();
  });
  apply();
})();
