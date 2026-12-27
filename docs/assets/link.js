(() => {
  const root = document.querySelector(".lk");
  if (!root) return;
  const $ = (selector, scope = root) => scope.querySelector(selector);
  const still = matchMedia("(prefers-reduced-motion: reduce)");
  const element = (tag, className, text) => {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
  };
  const button = (text, action, className) => {
    const node = element("button", className, text);
    node.type = "button";
    node.addEventListener("click", action);
    return node;
  };

  const requests = [
    ["GET", "/v1/products", 200, 131, "{\n  \"items\": [\n    { \"name\": \"Verdigris kettle\", \"price\": 42 }\n  ]\n}"],
    ["POST", "/v1/orders", 201, 412, "{\n  \"order\": 1842,\n  \"state\": \"packed\"\n}"],
    ["GET", "/v1/cart", 200, 96, "{\n  \"count\": 2,\n  \"total\": 60\n}"],
  ];
  const failures = [
    ["POST", "/v1/payments", 500, 720, "{\n  \"error\": \"The bank did not answer\"\n}"],
    ["GET", "/v1/coupons/SPRING", 404, 122, "{\n  \"error\": \"No such coupon\"\n}"],
  ];
  const logs = [["Checkout", "Cart refreshed"], ["Auth", "Session renewed"], ["Sync", "Saved for offline use"]];

  const state = { link: "off", paired: false, phoneAccepted: false, deskAccepted: false, epoch: 0, code: "" };
  const events = [];
  const received = new Set();
  const flying = new Set();
  const files = [];
  let nextId = 0;
  let openFile = null;
  let touchedAt = 0;
  let visible = false;
  let beat = 0;

  const parts = {
    pair: $(".lk-pair"),
    phoneList: $(".lk-phone .lk-list"),
    phoneDetail: $(".lk-phone .lk-detail"),
    phoneCount: $(".lk-phone .lk-bar span"),
    deskList: $(".lk-desk .lk-list"),
    deskDetail: $(".lk-desk .lk-detail"),
    deskTitle: $(".lk-desk .lk-bar b"),
    deskCount: $(".lk-desk .lk-bar span"),
    device: $(".lk-device"),
    files: $(".lk-files"),
    ask: $(".lk-ask"),
    wire: $(".lk-wire"),
    svg: $(".lk-wire svg"),
    path: $(".lk-wire path"),
    caption: $(".lk-caption"),
  };

  const say = text => { parts.caption.textContent = text; };

  function make(kind) {
    const id = ++nextId;
    const time = new Date().toLocaleTimeString("en-GB");
    if (kind === "log") {
      const [label, message] = logs[id % logs.length];
      return { id, time, kind, label, message };
    }
    const source = kind === "error" ? failures : requests;
    const [method, path, status, ms, body] = source[id % source.length];
    return { id, time, kind, method, path, status, ms, body };
  }

  function row(item, detail) {
    const isLog = item.kind === "log";
    const tone = isLog ? "note" : item.status >= 400 ? "bad" : "";
    const node = button("", () => showDetail(detail, item), `lk-item ${tone}`);
    const text = element("span");
    text.append(
      element("b", "", isLog ? item.message : `${item.method} ${item.path}`),
      element("small", "", isLog ? `${item.label} · ${item.time}` : `api.example.shop · ${item.ms} ms · ${item.time}`),
    );
    node.append(element("i"), text, element("em", "", isLog ? "LOG" : item.status));
    node.dataset.id = item.id;
    return node;
  }

  function showDetail(panel, item) {
    const close = button("Back", () => { panel.hidden = true; });
    panel.replaceChildren(close);
    if (item.kind === "log") {
      panel.append(element("h4", "", item.message), element("pre", "", `Level: info\nLabel: ${item.label}\nTime: ${item.time}`));
    } else {
      const headers = element("dl");
      for (const [key, value] of [["Authorization", "<private>"], ["Content-Type", "application/json"], ["Status", item.status], ["Duration", `${item.ms} ms`]]) {
        headers.append(element("dt", "", key), element("dd", "", value));
      }
      panel.append(element("h4", "", `${item.method} ${item.path}`), headers, element("h4", "", "Response body"), element("pre", "", item.body));
    }
    panel.hidden = false;
    close.focus({ preventScroll: true });
  }

  function sync(list, items, detail, empty) {
    const wanted = new Map(items.map(item => [String(item.id), item]));
    for (const node of [...list.children]) {
      if (!wanted.has(node.dataset.id)) node.remove();
    }
    const shown = new Set([...list.children].map(node => node.dataset.id));
    const added = items.filter(item => !shown.has(String(item.id)));
    for (const item of added) {
      const node = row(item, detail);
      if (added.length < 3) node.classList.add("fresh");
      const after = [...list.children].find(other => Number(other.dataset.id) < item.id);
      list.insertBefore(node, after || null);
    }
    if (!items.length) list.append(element("p", "lk-empty", empty));
  }

  function renderLists() {
    sync(parts.phoneList, events, parts.phoneDetail, "No requests yet. Press a button below.");
    parts.phoneCount.textContent = `${events.length} recorded`;
    const file = files.find(entry => entry.id === openFile);
    const items = file ? file.events : events.filter(event => received.has(event.id));
    const empty = state.paired ? "Nothing received yet." : "Waiting for your app. Pair it from the phone.";
    sync(parts.deskList, items, parts.deskDetail, empty);
    parts.deskTitle.textContent = file ? file.name : "Network and logs";
    parts.deskCount.textContent = file ? "Read only file" : `${items.length} received`;
  }

  function renderPair() {
    const card = parts.pair;
    const hadFocus = card.contains(document.activeElement);
    const actions = element("div");
    const content = [];
    const waiting = events.filter(event => !received.has(event.id)).length;
    if (state.link === "off") {
      content.push(element("strong", "", "Pulsios Viewer found"), element("p", "", "Studio Mac. Not paired, nothing is sent."));
      actions.append(button("Pair", touch(startPairing), "lk-main"));
    } else if (state.link === "code") {
      content.push(element("strong", "", "Pair with Studio Mac"), element("p", "lk-code", state.code), element("p", "", state.phoneAccepted ? "Waiting for the computer" : "Accept only if the computer shows the same code."));
      const match = button("Codes match", touch(acceptPhone), "lk-main");
      match.disabled = state.phoneAccepted;
      actions.append(match, button("Cancel", touch(cancelPairing)));
    } else if (state.link === "on") {
      content.push(element("strong", "", "Connected, sending logs"), element("p", "", "Studio Mac"));
      actions.append(button("Disconnect", touch(disconnect)));
    } else {
      content.push(element("strong", "", "Studio Mac is offline"), element("p", "", waiting ? `${waiting} waiting to be sent` : "Recording goes on"));
      actions.append(button("Reconnect", touch(reconnect), "lk-main"));
    }
    card.replaceChildren(...content, actions);
    if (hadFocus) actions.querySelector("button:not(:disabled)")?.focus({ preventScroll: true });
  }

  function renderDevice() {
    const box = parts.device;
    box.classList.toggle("on", state.paired && openFile === null);
    if (!state.paired) {
      box.replaceChildren(element("span", "", "No paired devices yet"));
      return;
    }
    const online = state.link === "on";
    const name = element("strong");
    name.append(element("i", `lk-dot ${online ? "on" : ""}`), "Kettle Shop");
    box.replaceChildren(
      name,
      element("small", "", `Pixel · Android · ${online ? "Online" : "Offline"}`),
      button("Show", touch(() => { openFile = null; parts.deskDetail.hidden = true; render(); })),
      button("Unpair", touch(unpair)),
    );
  }

  function renderFiles() {
    parts.files.replaceChildren(...files.map(file => {
      const node = button(file.name, touch(() => { openFile = file.id; parts.deskDetail.hidden = true; render(); }), "lk-file");
      node.setAttribute("aria-pressed", openFile === file.id);
      return node;
    }));
    if (!files.length) parts.files.append(element("p", "lk-box", "Export a session on the phone"));
  }

  function renderAsk() {
    const ask = state.link === "code";
    parts.ask.hidden = !ask;
    if (!ask) return;
    const panel = element("div");
    const actions = element("div");
    const accept = button("Accept", touch(acceptDesk), "lk-main");
    accept.disabled = state.deskAccepted;
    actions.append(button("Reject", touch(cancelPairing)), accept);
    panel.append(element("strong", "", "Kettle Shop wants to send logs"), element("p", "lk-code", state.code), element("p", "", state.deskAccepted ? "Waiting for the phone" : "Accept only if the phone shows the same code."), actions);
    parts.ask.replaceChildren(panel);
  }

  function render() {
    root.classList.toggle("is-on", state.link === "on");
    renderLists();
    renderPair();
    renderDevice();
    renderFiles();
    renderAsk();
  }

  function touch(action) {
    return event => {
      if (event?.isTrusted) touchedAt = performance.now();
      action();
    };
  }

  function drawWire() {
    const { clientWidth: width, clientHeight: height } = parts.wire;
    if (!width || !height) return;
    parts.svg.setAttribute("viewBox", `0 0 ${width} ${height}`);
    const x = width / 2, y = height / 2;
    const d = width > height * 1.5
      ? `M${x} 0V${y - 20}l-7 5l7 5l22 6l-44 8l27 6l-5 4V${height}`
      : `M0 ${y}H${x - 22}l6 -9l7 9l8 26l8 -62l10 48l7 -12H${width}`;
    parts.path.setAttribute("d", d);
  }

  function send(item, delay = 0) {
    if (state.link !== "on" || received.has(item.id) || flying.has(item.id)) return;
    const epoch = state.epoch;
    const arrive = () => {
      flying.delete(item.id);
      if (epoch !== state.epoch) return;
      received.add(item.id);
      renderLists();
    };
    flying.add(item.id);
    if (still.matches) {
      arrive();
      return;
    }
    setTimeout(() => {
      if (epoch !== state.epoch) {
        arrive();
        return;
      }
      const packet = element("span", "lk-packet");
      parts.wire.append(packet);
      const length = parts.path.getTotalLength();
      const from = performance.now();
      const step = now => {
        const progress = Math.min(1, (now - from) / 900);
        const point = parts.path.getPointAtLength(length * progress);
        packet.style.transform = `translate(${point.x}px, ${point.y}px)`;
        if (progress < 1 && epoch === state.epoch) {
          requestAnimationFrame(step);
        } else {
          packet.remove();
          arrive();
        }
      };
      requestAnimationFrame(step);
    }, delay);
  }

  function backfill() {
    const missing = events.filter(event => !received.has(event.id)).reverse();
    missing.forEach((item, index) => send(item, index * 160));
    return missing.length;
  }

  function emit(kind) {
    const item = make(kind);
    events.unshift(item);
    if (events.length > 30) received.delete(events.pop().id);
    renderLists();
    if (state.link === "away") renderPair();
    send(item);
  }

  function startPairing() {
    state.link = "code";
    state.phoneAccepted = false;
    state.deskAccepted = false;
    const digits = String(Math.floor(Math.random() * 1000000)).padStart(6, "0");
    state.code = `${digits.slice(0, 3)} ${digits.slice(3)}`;
    say("Both screens show the same code. Accept it on each.");
    render();
  }

  function finishPairing() {
    if (!state.phoneAccepted || !state.deskAccepted) {
      render();
      return;
    }
    state.paired = true;
    state.link = "on";
    openFile = null;
    render();
    say(`Paired. ${backfill()} recorded items travel to the computer.`);
  }

  function acceptPhone() { state.phoneAccepted = true; finishPairing(); }
  function acceptDesk() { state.deskAccepted = true; finishPairing(); }

  function cancelPairing() {
    state.link = "off";
    say("Pairing stopped. Nothing was sent.");
    render();
  }

  function disconnect() {
    state.epoch++;
    state.link = "away";
    say("Disconnected. The computer keeps what it has.");
    render();
  }

  function reconnect() {
    state.link = "on";
    render();
    say(`Reconnected on its own key. ${backfill()} missed items are filled in, with no duplicates.`);
  }

  function unpair() {
    state.epoch++;
    state.paired = false;
    state.link = "off";
    received.clear();
    parts.deskDetail.hidden = true;
    say("Unpaired. The computer forgot the device.");
    render();
  }

  function exportSession() {
    const id = files.length ? files[0].id + 1 : 1;
    files.unshift({ id, name: `KettleShop-${id}.pulsios`, events: events.slice() });
    files.splice(3);
    say("The whole session became one file. Open it under Files. This demo keeps it on the page.");
    renderFiles();
  }

  const actions = { request: () => emit("request"), error: () => emit("error"), log: () => emit("log"), export: exportSession };
  for (const node of root.querySelectorAll("[data-action]")) node.addEventListener("click", touch(actions[node.dataset.action]));
  root.addEventListener("pointerdown", () => { touchedAt = performance.now(); });
  root.addEventListener("keydown", () => { touchedAt = performance.now(); });

  function play() {
    if (still.matches || !visible || document.hidden) return;
    if (touchedAt && performance.now() - touchedAt < 12000) return;
    if (!parts.phoneDetail.hidden || !parts.deskDetail.hidden) return;
    beat++;
    if (state.link === "off") {
      if (beat % 2 === 0) startPairing();
    } else if (state.link === "code") {
      if (!state.phoneAccepted) acceptPhone(); else acceptDesk();
    } else if (state.link === "away") {
      if (beat % 4 === 0) reconnect(); else emit("request");
    } else if (beat % 11 === 0) {
      disconnect();
    } else {
      emit(["request", "log", "request", "error"][beat % 4]);
    }
  }

  new IntersectionObserver(([entry]) => { visible = entry.isIntersecting; }, { threshold: .2 }).observe($(".lk-stage"));
  new ResizeObserver(drawWire).observe(parts.wire);
  setInterval(play, 1900);
  for (const kind of ["request", "log", "request"]) events.unshift(make(kind));
  say("Press Pair on the phone, or just watch.");
  render();
})();
