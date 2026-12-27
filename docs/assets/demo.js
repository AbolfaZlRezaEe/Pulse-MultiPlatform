/* A replica of the Pulsios inspector for the landing page. All data here is made up. */
(() => {
  const demo = document.querySelector(".demo");
  const device = demo.querySelector(".device");
  const app = demo.querySelector(".app");
  const caption = demo.querySelector(".caption");
  const $$ = (selector, scope = demo) => [...scope.querySelectorAll(selector)];

  const PRIVATE = "<private>";
  const HOST = "api.shop.example";
  const json = value => JSON.stringify(value, null, 2);
  const escape = value => String(value).replace(/[&<>"]/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" }[c]));
  const bytes = size => size < 1000 ? `${size} B` : `${(size / 1000).toFixed(1)} KB`;
  const duration = ms => ms < 1000 ? `${ms} ms` : `${(ms / 1000).toFixed(2)} s`;
  const REASONS = { 200: "OK", 201: "Created", 204: "No Content", 304: "Not Modified", 401: "Unauthorized", 404: "Not Found", 429: "Too Many Requests", 500: "Internal Server Error" };

  function task(id, time, method, path, code, ms, extra = {}) {
    const host = extra.host || HOST;
    const body = extra.send ? json(extra.send) : "";
    const reply = extra.reply ? json(extra.reply) : "";
    const original = { Accept: "application/json", Authorization: PRIVATE };
    if (body) original["Content-Type"] = "application/json";
    const current = { ...original, "Accept-Encoding": "gzip", "User-Agent": "Shop/4.2", Host: host };
    const headers = code ? { "Content-Type": extra.type || "application/json", Date: "Sat, 26 Dec 2026 09:20:41 GMT", "X-Request-Id": `req-${id}8f2c`, ...(extra.headers || {}) } : {};
    const state = extra.error ? "failure" : !code ? "pending" : code >= 400 ? "failure" : "success";
    return { kind: "task", id, time, method, host, path, code, ms, state, body, reply, original, current, headers, error: extra.error };
  }
  const log = (id, time, level, label, message, metadata) => ({ kind: "log", id, time, level, label, message, metadata });

  const entries = [
    task("t1", "12:50:41", "GET", "/v1/orders/1842/tracking", 0, 0),
    log("l1", "12:50:40", "Info", "Checkout", "Cart restored with 3 items", { cart: "c-5531", items: "3" }),
    task("t2", "12:50:39", "POST", "/v1/payments", 500, 720, { send: { order: 1842, amount: "48.90", card_number: PRIVATE }, reply: { error: "gateway_unavailable", retry: true } }),
    log("l2", "12:50:39", "Error", "Checkout", "Payment failed: gateway unavailable", { order: "1842" }),
    task("t3", "12:50:36", "POST", "/v1/session", 201, 412, { send: { email: PRIVATE, password: PRIVATE, device: "Pixel 9" }, reply: { token: PRIVATE, expires_in: 3600 }, headers: { "Set-Cookie": PRIVATE } }),
    task("t4", "12:50:35", "GET", "/v1/profile", 200, 96, { reply: { id: 204, name: "Mina Karimi", email: PRIVATE, plan: "family" } }),
    task("t5", "12:50:33", "GET", "/v1/search?q=lamp", 429, 53, { reply: { error: "slow_down" }, headers: { "Retry-After": "8" } }),
    log("l3", "12:50:32", "Warning", "Search", "Rate limited, retrying in 8 seconds", { query: "lamp" }),
    task("t6", "12:50:31", "GET", "/v1/products", 200, 1304, { reply: { items: [{ id: 7, name: "Desk lamp", price: "34.50" }, { id: 12, name: "Oak shelf", price: "61.20" }], page: 1 } }),
    task("t7", "12:50:28", "PUT", "/v1/cart/items/7", 200, 247, { send: { quantity: 2 }, reply: { items: 3, total: "48.90" } }),
    task("t8", "12:50:24", "GET", "/images/lamp.webp", 0, 30000, { host: "cdn.shop.example", error: "The request timed out." }),
    log("l4", "12:50:22", "Debug", "Network", "Using cached catalog from disk", { age: "42 s" }),
    task("t9", "12:50:20", "DELETE", "/v1/cart/items/3", 204, 141),
  ];

  const state = { platform: "android", theme: document.documentElement.dataset.theme || "dark", mode: "network", search: "", errors: false, ascending: false, status: "any", method: "any", hosts: new Set(), tab: "request", current: false, stack: [], sheet: false, scroll: 0 };
  const byId = id => entries.find(entry => entry.id === id);
  const isError = entry => entry.kind === "task" ? entry.state === "failure" : entry.level === "Error";
  const tone = entry => entry.kind === "log" ? { Error: "red", Warning: "orange", Info: "accent", Debug: "gray" }[entry.level] : { success: "green", failure: "red", pending: "orange" }[entry.state];
  const statusTitle = entry => entry.error ? "Timed Out" : entry.state === "pending" ? "Pending" : `${entry.code}`;
  const isFiltered = () => state.status !== "any" || state.method !== "any" || state.hosts.size > 0;

  function visible() {
    const term = state.search.trim().toLowerCase();
    const list = entries.filter(entry => {
      if (state.mode === "network" && entry.kind !== "task") return false;
      if (state.mode === "logs" && entry.kind !== "log") return false;
      if (state.errors && !isError(entry)) return false;
      if (entry.kind === "task") {
        if (state.method !== "any" && entry.method !== state.method) return false;
        if (state.hosts.size && !state.hosts.has(entry.host)) return false;
        if (state.status === "errors" && entry.state !== "failure") return false;
        if (state.status.length === 3 && state.status.endsWith("xx") && `${entry.code}`[0] !== state.status[0]) return false;
      } else if (isFiltered() && state.mode === "all") {
        return false;
      }
      const text = entry.kind === "task" ? `${entry.method} ${entry.host}${entry.path} ${statusTitle(entry)}` : `${entry.label} ${entry.level} ${entry.message}`;
      return !term || text.toLowerCase().includes(term);
    });
    return state.ascending ? list.reverse() : list;
  }

  const tag = method => `<b class="tag">${method}</b>`;
  const chevron = '<span class="chev" aria-hidden="true">&#8250;</span>';
  const segmented = (label, act, options, selected) => `<div class="seg" role="group" aria-label="${label}">${options.map(([value, title]) => `<button type="button" data-act="${act}" data-value="${value}" aria-pressed="${value === selected}">${title}</button>`).join("")}</div>`;
  const cell = (title, detail, route) => `<button type="button" class="cell" ${route ? `data-act="open" data-route="${route}"` : "disabled"}><span>${title}</span><em>${detail}</em>${chevron}</button>`;
  const bar = (title, subtitle) => `<div class="bar"><button type="button" class="back" data-act="back" aria-label="Back">&#8249;</button><div class="title"><strong>${escape(title)}</strong>${subtitle ? `<small>${escape(subtitle)}</small>` : ""}</div></div>`;

  function row(entry) {
    if (entry.kind === "log") {
      return `<button type="button" class="item ${tone(entry)}" data-act="open" data-route="log" data-id="${entry.id}"><span class="meta"><strong>${entry.level}</strong><span>${entry.label}</span><time>${entry.time}</time></span><span class="msg">${escape(entry.message)}</span></button>`;
    }
    const size = entry.reply ? ` · ${bytes(entry.reply.length)}` : "";
    const time = entry.state === "pending" ? "" : `${duration(entry.ms)}${size}`;
    return `<button type="button" class="item ${tone(entry)}" data-act="open" data-route="task" data-id="${entry.id}"><span class="meta"><strong>${statusTitle(entry)}</strong><span>${time}</span><time>${entry.time}</time></span><span class="url">${tag(entry.method)}<span>${escape(entry.path)}</span></span><span class="host">${entry.host}</span></button>`;
  }

  function consoleScreen() {
    return `<div class="top"><img src="favicon.svg" alt="" width="32" height="32"><div class="title"><strong></strong><small></small></div></div>
<div class="search"><span aria-hidden="true">&#9906;</span><input type="search" placeholder="Search" aria-label="Search" value="${escape(state.search)}"></div>
${segmented("Console mode", "mode", [["all", "All"], ["network", "Network"], ["logs", "Logs"]], state.mode)}
<div class="chips"><button type="button" data-act="filters" aria-haspopup="dialog">Filters</button><button type="button" class="errors" data-act="errors" aria-pressed="${state.errors}">Errors only</button><button type="button" data-act="sort" aria-label="Sort by date"></button></div>
<div class="list"></div>`;
  }

  function updateConsole() {
    const screen = app.querySelector(".screen");
    if (state.stack.length) return;
    const list = visible();
    const [title, unit] = { all: ["Console", "Items"], network: ["Network", "Tasks"], logs: ["Logs", "Logs"] }[state.mode];
    screen.querySelector(".title strong").textContent = title;
    screen.querySelector(".title small").textContent = `${list.length} ${unit}`;
    screen.querySelector('[data-act="filters"]').classList.toggle("active", isFiltered());
    const sort = screen.querySelector('[data-act="sort"]');
    sort.textContent = `${state.ascending ? "\u2191" : "\u2193"} Date`;
    const empty = state.search ? `<p class="empty"><strong>No Results for “${escape(state.search)}”</strong>Check the spelling or try a new search.</p>` : '<p class="empty">Empty</p>';
    screen.querySelector(".list").innerHTML = list.map(row).join("") || empty;
  }

  function preview(body) {
    return body ? `<button type="button" class="card pre" data-act="open" data-route="${state.tab}-body" aria-label="Open ${state.tab} body">${escape(body)}</button>` : "";
  }

  function detailsScreen(entry) {
    const headers = state.current ? entry.current : entry.original;
    const reason = entry.error ? "Timed Out" : entry.state === "pending" ? "Pending" : REASONS[entry.code];
    let content;
    if (state.tab === "request") {
      content = `<div class="section"><span>Request Type</span>${segmented("Request Type", "current", [["0", "Original"], ["1", "Current"]], state.current ? "1" : "0")}</div>
<div class="card">${cell("Body", bytes(entry.body.length), entry.body && "request-body")}${cell("Headers", Object.keys(headers).length, "request-headers")}${cell("Cookies", 0)}${cell("cURL Representation", "", "curl")}</div>${preview(entry.body)}`;
    } else if (state.tab === "response") {
      const count = Object.keys(entry.headers).length;
      const cookies = entry.headers["Set-Cookie"] ? 1 : 0;
      content = `<div class="card">${cell("Body", bytes(entry.reply.length), entry.reply && "response-body")}${cell("Headers", count, count && "response-headers")}${cell("Cookies", cookies, cookies && "cookies")}</div>${preview(entry.reply)}`;
    } else {
      content = `<div class="transfer"><div><small>Sent</small><b>${bytes(sent(entry))}</b><span>Headers: ${bytes(headerSize(entry.current))}</span><span>Body: ${bytes(entry.body.length)}</span></div><div><small>Received</small><b>${bytes(received(entry))}</b><span>Headers: ${bytes(headerSize(entry.headers))}</span><span>Body: ${bytes(entry.reply.length)}</span></div></div><div class="card">${cell("Metrics", "", entry.state !== "pending" && "metrics")}</div>`;
    }
    const segments = entry.path.split("?")[0].split("/").filter(Boolean);
    return `${bar(segments.at(-1), entry.host)}<div class="scroll">
<div class="hero-card ${tone(entry)}">${entry.code ? `<span class="big">${entry.code}</span>` : ""}<div><strong>${reason}</strong><p>${tag(entry.method)} ${escape(entry.path)}</p></div></div>
${entry.error ? `<div class="card note">${entry.error}</div>` : ""}
<div class="tiles"><div><small>Duration</small><b>${entry.state === "pending" ? "–" : duration(entry.ms)}</b></div><div><small>Sent</small><b>${bytes(sent(entry))}</b></div><div><small>Received</small><b>${bytes(received(entry))}</b></div></div>
${segmented("Details", "tab", [["request", "Request"], ["response", "Response"], ["metrics", "Metrics"]], state.tab)}
${content}</div>`;
  }

  const headerSize = headers => Object.entries(headers).reduce((sum, [name, value]) => sum + name.length + String(value).length + 4, 0);
  const sent = entry => headerSize(entry.current) + entry.body.length;
  const received = entry => headerSize(entry.headers) + entry.reply.length;

  const pairs = object => `<div class="card pairs">${Object.entries(object).map(([name, value]) => `<p><span>${escape(name)}</span><code>${escape(value)}</code></p>`).join("")}</div>`;
  const text = value => `<pre class="card pre">${escape(value)}</pre>`;

  function metrics(entry) {
    const names = ["Queued", "DNS", "TCP", "Secure", "Request", "Waiting", "Download"];
    const weights = [7, 9, 41, 63, 18, 486, 96];
    const values = entry.error ? [7, 9, 41, 63, 18, entry.ms - 138, 0] : weights.map(weight => Math.round(entry.ms * weight / 720));
    if (!entry.error) values[5] += entry.ms - values.reduce((a, b) => a + b, 0);
    let start = 0;
    const rows = names.map((name, index) => {
      const heading = { 0: "Scheduling", 1: "Connection", 4: "Response" }[index];
      const line = `<p class="time t${index}"><span>${name}</span><i><b style="left:${start / entry.ms * 100}%;width:${Math.max(1, values[index] / entry.ms * 100)}%"></b></i><em>${duration(values[index])}</em></p>`;
      start += values[index];
      return (heading ? `<h4>${heading}</h4>` : "") + line;
    }).join("");
    return `<div class="card timings"><p class="total ${tone(entry)}"><strong>${entry.error ? "Timed Out" : `${entry.code} ${REASONS[entry.code]}`}</strong><em>${duration(entry.ms)}</em></p>${rows}<p class="total"><span>Total</span><em>${duration(entry.ms)}</em></p></div>`;
  }

  function childScreen(route, entry) {
    const headers = state.current ? entry.current : entry.original;
    const command = entry.kind === "task" ? [`curl "https://${entry.host}${entry.path}"`, `-X ${entry.method}`, ...Object.entries(headers).map(([name, value]) => `-H "${name}: ${value}"`), ...(entry.body ? [`-d '${JSON.stringify(JSON.parse(entry.body))}'`] : [])].join(" \\\n  ") : "";
    const [title, content] = {
      "request-body": () => ["Request Body", text(entry.body)],
      "response-body": () => ["Response Body", text(entry.reply)],
      "request-headers": () => ["Request Headers", pairs(headers)],
      "response-headers": () => ["Response Headers", pairs(entry.headers)],
      cookies: () => ["Response Cookies", pairs({ session: PRIVATE })],
      curl: () => ["cURL Representation", text(command)],
      metrics: () => ["Metrics", metrics(entry)],
      log: () => ["Message Details", pairs({ Level: entry.level, Label: entry.label, Date: `26 Dec 2026, ${entry.time}` }) + `<h4>Message</h4>${text(entry.message)}<h4>Metadata</h4>${pairs(entry.metadata)}`],
    }[route]();
    return `${bar(title)}<div class="scroll">${content}</div>`;
  }

  function render(direction) {
    const top = state.stack.at(-1);
    let html;
    if (!top) html = consoleScreen();
    else html = top.route === "task" ? detailsScreen(byId(top.id)) : childScreen(top.route, byId(top.id));
    app.innerHTML = `<div class="screen ${direction || ""}">${html}</div>`;
    if (!top) {
      updateConsole();
      app.querySelector(".list").scrollTop = state.scroll;
    }
  }

  const focus = selector => app.querySelector(selector)?.focus({ preventScroll: true });

  function open(route, id) {
    const list = app.querySelector(".list");
    if (list) state.scroll = list.scrollTop;
    if (route === "task") state.tab = "request";
    state.stack.push({ route, id, from: route === "task" || route === "log" ? `[data-id="${id}"]` : `[data-route="${route}"]` });
    render("push");
    focus(".back");
  }

  function back() {
    const left = state.stack.pop();
    render("pop");
    focus(left.from);
  }

  function choice(label, name, options) {
    return `<label class="cell"><span>${label}</span><select data-filter="${name}">${options.map(([value, title]) => `<option value="${value}"${state[name] === value ? " selected" : ""}>${title}</option>`).join("")}</select></label>`;
  }

  function openFilters() {
    state.sheet = true;
    app.querySelector(".screen").inert = true;
    const hosts = [...new Set(entries.filter(entry => entry.kind === "task").map(entry => entry.host))];
    app.insertAdjacentHTML("beforeend", `<div class="scrim" data-act="done"></div><div class="sheet" role="dialog" aria-modal="true" aria-label="Filters"><div class="sheet-bar"><strong>Filters</strong><button type="button" data-act="done">Done</button></div><div class="scroll">
<h4>Response</h4><div class="card">${choice("Status Code", "status", [["any", "Any"], ["2xx", "Success (2xx)"], ["4xx", "Client Errors (4xx)"], ["5xx", "Server Errors (5xx)"], ["errors", "All Errors"]])}</div>
<h4>Request</h4><div class="card">${choice("HTTP Method", "method", ["any", "GET", "POST", "PUT", "DELETE"].map(value => [value, value === "any" ? "Any" : value]))}</div>
<h4>Hosts</h4><div class="card">${hosts.map(host => `<label class="cell"><span>${host}</span><input type="checkbox" data-host="${host}"${state.hosts.has(host) ? " checked" : ""}></label>`).join("")}</div>
<div class="card"><button type="button" class="cell reset" data-act="reset">Reset All</button></div></div></div>`);
    focus(".sheet-bar button");
  }

  function closeFilters() {
    state.sheet = false;
    $$(".sheet, .scrim", app).forEach(element => element.remove());
    app.querySelector(".screen").inert = false;
    updateConsole();
    focus('[data-act="filters"]');
  }

  function press(scope, value) {
    $$("button", scope).forEach(button => button.setAttribute("aria-pressed", button.dataset.value === value));
  }

  app.addEventListener("click", event => {
    const target = event.target.closest("[data-act]");
    if (!target) return;
    const { act, value, route, id } = target.dataset;
    if (act === "open") open(route, id || state.stack.at(-1).id);
    else if (act === "back") back();
    else if (act === "mode") { state.mode = value; state.scroll = 0; press(target.parentElement, value); updateConsole(); }
    else if (act === "errors") { state.errors = !state.errors; target.setAttribute("aria-pressed", state.errors); updateConsole(); }
    else if (act === "sort") { state.ascending = !state.ascending; updateConsole(); }
    else if (act === "filters") openFilters();
    else if (act === "done") closeFilters();
    else if (act === "reset") { state.status = state.method = "any"; state.hosts.clear(); closeFilters(); openFilters(); }
    else if (act === "tab" || act === "current") {
      if (act === "tab") state.tab = value; else state.current = value === "1";
      const scroll = app.querySelector(".scroll").scrollTop;
      render();
      app.querySelector(".scroll").scrollTop = scroll;
      focus(`[data-act="${act}"][data-value="${value}"]`);
    }
  });
  app.addEventListener("input", event => {
    const { filter, host } = event.target.dataset;
    if (filter) state[filter] = event.target.value;
    else if (host) state.hosts[event.target.checked ? "add" : "delete"](host);
    else { state.search = event.target.value; updateConsole(); }
  });
  app.addEventListener("keydown", event => {
    if (event.key !== "Escape") return;
    if (state.sheet) closeFilters();
    else if (state.stack.length) back();
  });

  /* platform and theme switchers */
  const captions = {
    android: "Android phone. OkHttp traffic is recorded with one call.",
    ios: "iPhone. URLSession and Ktor traffic is recorded with one call.",
    macos: "A macOS window next to your app.",
    linux: "The same window on Linux.",
    windows: "The same window on Windows.",
  };
  const slider = demo.querySelector(".slider");
  const tablist = demo.querySelector(".tabs");
  const tabs = $$('[role="tab"]');
  function moveSlider() {
    const tab = tabs.find(item => item.getAttribute("aria-selected") === "true");
    slider.style.width = `${tab.offsetWidth}px`;
    slider.style.height = `${tab.offsetHeight}px`;
    slider.style.transform = `translate(${tab.offsetLeft}px, ${tab.offsetTop}px)`;
  }
  function select(tab) {
    for (const other of tabs) {
      other.setAttribute("aria-selected", other === tab);
      other.tabIndex = other === tab ? 0 : -1;
    }
    state.platform = tab.dataset.platform;
    device.dataset.platform = state.platform;
    device.setAttribute("aria-labelledby", tab.id);
    caption.textContent = captions[state.platform];
    moveSlider();
  }
  tabs.forEach((tab, index) => {
    tab.addEventListener("click", () => select(tab));
    tab.addEventListener("keydown", event => {
      const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key];
      if (!step) return;
      const target = tabs[(index + step + tabs.length) % tabs.length];
      select(target);
      target.focus();
    });
  });
  const themes = demo.querySelector(".theme");
  themes.addEventListener("click", event => {
    const button = event.target.closest("button");
    if (!button) return;
    ownTheme = true;
    paintTheme(button.dataset.value);
  });
  /* the demo follows the page theme until the visitor picks one for the demo itself */
  let ownTheme = false;
  function paintTheme(value) {
    state.theme = value;
    device.dataset.theme = value;
    press(themes, value);
  }
  document.addEventListener("themechange", event => { if (!ownTheme) paintTheme(event.detail); });

  paintTheme(state.theme);
  render();
  select(tabs[0]);
  demo.classList.add("ready");
  new ResizeObserver(moveSlider).observe(tablist);
  document.fonts.ready.then(() => {
    moveSlider();
    requestAnimationFrame(() => tablist.classList.add("sliding"));
  });
})();
