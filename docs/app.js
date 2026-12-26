(() => {
  const root = document.documentElement;
  const $ = (selector, scope = document) => scope.querySelector(selector);
  const $$ = (selector, scope = document) => [...scope.querySelectorAll(selector)];
  const clamp = value => Math.min(1, Math.max(0, value));
  const motionQuery = matchMedia("(prefers-reduced-motion: reduce)");
  let motion = !motionQuery.matches;

  /* reveals and counters */
  function count(element) {
    const end = Number(element.dataset.count);
    if (!motion) return;
    const from = performance.now();
    const tick = now => {
      const progress = clamp((now - from) / 1400);
      element.textContent = Math.round(end * (1 - Math.pow(1 - progress, 3)));
      if (progress < 1) requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  }
  const reveal = new IntersectionObserver(entries => {
    for (const entry of entries) {
      if (!entry.isIntersecting) continue;
      entry.target.classList.add("in");
      $$("[data-count]", entry.target).forEach(count);
      reveal.unobserve(entry.target);
    }
  }, { threshold: 0.15 });
  $$(".reveal, .timing").forEach(element => reveal.observe(element));

  /* live request log */
  const list = $(".rows");
  const samples = [
    ["ok", "GET", "/v1/cart", 200, 131], ["ok", "PUT", "/v1/cart/items", 200, 247],
    ["ok", "GET", "/v1/images/lamp", 200, 64], ["bad", "DELETE", "/v1/cart/items/7", 403, 88],
    ["ok", "POST", "/v1/orders", 201, 533], ["warn", "GET", "/v1/search?q=desk", 429, 41],
    ["ok", "GET", "/v1/orders/1842", 200, 172], ["bad", "POST", "/v1/payments", 500, 720],
  ];
  let next = 0;
  let logVisible = false;
  new IntersectionObserver(([entry]) => { logVisible = entry.isIntersecting; }).observe(list);
  setInterval(() => {
    if (!motion || !logVisible || document.hidden) return;
    const [tone, method, path, code, ms] = samples[next++ % samples.length];
    const row = list.lastElementChild.cloneNode(true);
    row.className = `row ${tone} enter`;
    $(".method", row).textContent = method === "DELETE" ? "DEL" : method;
    $(".path", row).textContent = path;
    $(".code-n", row).textContent = code;
    $(".ms", row).textContent = `${ms} ms`;
    list.lastElementChild.remove();
    list.prepend(row);
    [...list.children].forEach((item, index) => item.style.setProperty("--i", index));
    requestAnimationFrame(() => requestAnimationFrame(() => row.classList.remove("enter")));
  }, 1500);

  /* platform tabs */
  const tablist = $(".tabs");
  const slider = $(".slider");
  const tabs = $$('[role="tab"]');
  function moveSlider() {
    const tab = tabs.find(item => item.getAttribute("aria-selected") === "true");
    slider.style.width = `${tab.offsetWidth}px`;
    slider.style.height = `${tab.offsetHeight}px`;
    slider.style.transform = `translate(${tab.offsetLeft}px, ${tab.offsetTop}px)`;
  }
  function select(tab) {
    for (const other of tabs) {
      const active = other === tab;
      other.setAttribute("aria-selected", active);
      other.tabIndex = active ? 0 : -1;
      const panel = document.getElementById(other.getAttribute("aria-controls"));
      panel.classList.toggle("active", active);
      panel.classList.toggle("switched", active);
    }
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
  moveSlider();
  requestAnimationFrame(() => tablist.classList.add("sliding"));

  /* menu and copy */
  const menu = $(".menu");
  const overlay = $("#overlay");
  function setMenu(open) {
    menu.setAttribute("aria-expanded", open);
    overlay.classList.toggle("open", open);
    document.body.style.overflow = open ? "hidden" : "";
  }
  menu.addEventListener("click", () => setMenu(menu.getAttribute("aria-expanded") !== "true"));
  overlay.addEventListener("click", () => setMenu(false));
  document.addEventListener("keydown", event => { if (event.key === "Escape") setMenu(false); });
  $$(".copy").forEach(button => {
    const label = $("span", button);
    button.addEventListener("click", async () => {
      try {
        await navigator.clipboard.writeText($("code", button.closest(".code")).textContent);
        label.textContent = "Copied";
      } catch {
        label.textContent = "Copy failed";
      }
      setTimeout(() => { label.textContent = "Copy"; }, 2000);
    });
  });
  const navLinks = $$(".links a[href^='#']");
  const spy = new IntersectionObserver(entries => {
    for (const entry of entries) {
      const link = navLinks.find(item => item.hash === `#${entry.target.id}`);
      if (link) link.setAttribute("aria-current", entry.isIntersecting);
    }
  }, { rootMargin: "-45% 0px -50% 0px" });
  navLinks.forEach(link => spy.observe($(link.hash)));

  /* scroll driven scenes: all positions are measured in layout(), scrolling only writes */
  const page = $(".page");
  const svg = $(".trace");
  const paths = $$("path", svg);
  const [, glow, line, comet] = paths;
  const packet = $(".packet");
  const story = $(".story");
  const rail = $(".rail");
  const stages = $$(".stage");
  const railItems = $$(".rail li");
  const stack = $(".stack");
  const layers = $$("[data-depth]", stack);
  const words = $$(".w");
  const wires = $$(".wire");
  const COMET = 140;

  let points = [];
  let lengths = [];
  let anchors = [];
  let nodes = [];
  let total = 0;
  let drawn = 0;
  let viewport = innerHeight;
  let maxScroll = 0;
  let storyTop = 0;
  let storySpan = 1;
  let stackTop = 0;
  let stackHeight = 1;
  let wordTops = [];
  let activeStage = 0;
  let frame = 0;

  function box(element) {
    let x = 0, y = 0;
    for (let node = element; node && node !== page; node = node.offsetParent) {
      x += node.offsetLeft;
      y += node.offsetTop;
    }
    return { x, y, width: element.offsetWidth, height: element.offsetHeight, cx: x + element.offsetWidth / 2, cy: y + element.offsetHeight / 2 };
  }

  function buildLine() {
    const width = page.clientWidth;
    const height = page.offsetHeight;
    const wide = width >= 1280;
    const edge = Math.max(0, (width - 1120) / 2) + 24;
    const gutter = { left: wide ? edge - 56 : width > 700 ? 32 : 20, right: width - edge + 56 };
    const amplitude = wide ? 24 : width > 700 ? 14 : 9;
    const log = box($(".log"));
    const marks = [];
    points = [];
    lengths = [];
    anchors = [];
    total = 0;

    const add = (x, y) => {
      const last = points[points.length - 1];
      if (last) total += Math.hypot(x - last[0], y - last[1]);
      points.push([x, y]);
      lengths.push(total);
      return total;
    };
    const anchor = (y, length) => {
      const previous = anchors[anchors.length - 1];
      anchors.push([previous ? Math.max(y, previous[0] + 1) : y, length]);
    };
    /* vertical run down one side with a heartbeat every few hundred pixels */
    const descend = (x, toY) => {
      let y = points[points.length - 1][1];
      while (toY - y > 520) {
        y += 340;
        add(x, y);
        add(x - amplitude * .4, y + 10);
        add(x, y + 20);
        add(x + amplitude, y + 32);
        add(x - amplitude, y + 48);
        add(x + amplitude * .5, y + 60);
        add(x, y + 68);
        y += 68;
      }
      add(x, toY);
    };
    /* horizontal run with a heartbeat in its widest empty stretch */
    const cross = (fromX, toX, y, taken) => {
      const low = Math.min(fromX, toX), high = Math.max(fromX, toX);
      const edges = [low, ...taken.flat(), high];
      let best = [low, low];
      for (let i = 0; i < edges.length; i += 2) {
        if (edges[i + 1] - edges[i] > best[1] - best[0]) best = [edges[i], edges[i + 1]];
      }
      if (best[1] - best[0] > 88) {
        const direction = Math.sign(toX - fromX);
        const at = offset => (best[0] + best[1]) / 2 + offset * direction;
        add(at(-36), y);
        add(at(-26), y - 10);
        add(at(-18), y);
        add(at(-8), y + 16);
        add(at(2), y - 44);
        add(at(14), y + 28);
        add(at(24), y);
        add(at(36), y);
      }
      add(toX, y);
    };

    let side = wide ? "right" : "left";
    if (wide) {
      add(log.cx, log.y + log.height);
    } else {
      add(gutter.left, log.y);
    }
    anchor(points[0][1], 0);

    wires.forEach((wire, index) => {
      const chips = $$(".node", wire).map(chip => ({ element: chip, ...box(chip) }));
      const zone = box(wire);
      const last = index === wires.length - 1;
      if (wide) {
        const y = chips[0].cy;
        const from = points[points.length - 1][0];
        const to = last ? width / 2 : index === 0 ? gutter.left : side === "left" ? gutter.right : gutter.left;
        if (index === 0) {
          add(from, y);
        } else {
          descend(from, y - 120);
          anchor(y - 120, total);
          add(from, y);
        }
        const start = total;
        const startIndex = points.length - 1;
        const taken = chips.map(chip => [chip.x - 8, chip.x + chip.width + 8]).sort((a, b) => a[0] - b[0]);
        cross(from, to, y, taken);
        for (const chip of chips) {
          const reach = start + Math.abs(chip.cx - points[startIndex][0]);
          marks.push({ element: chip.element, length: Math.min(reach, total) });
        }
        const end = total;
        if (last) {
          const card = box($(".final"));
          add(to, card.y);
          anchor(y - 80, start);
          anchor(card.y, total);
        } else {
          add(to, y + 120);
          anchor(y + (index === 0 ? 60 : 100), end);
          anchor(y + 120, total);
          side = to === gutter.left ? "left" : "right";
        }
      } else {
        descend(gutter.left, zone.cy - 24);
        add(gutter.left - amplitude * .5, zone.cy - 14);
        add(gutter.left, zone.cy - 4);
        add(gutter.left + amplitude, zone.cy + 8);
        add(gutter.left - amplitude, zone.cy + 22);
        add(gutter.left, zone.cy + 32);
        anchor(zone.cy + 32, total);
        for (const chip of chips) marks.push({ element: chip.element, length: total });
        if (last) {
          const card = box($(".final"));
          add(gutter.left, card.cy);
          add(card.x, card.cy);
          anchor(card.cy, total);
        }
      }
    });
    nodes = marks;

    const d = "M" + points.map(([x, y]) => `${x.toFixed(1)} ${y.toFixed(1)}`).join("L");
    svg.setAttribute("width", width);
    svg.setAttribute("height", height);
    paths.forEach(path => path.setAttribute("d", d));
    for (const path of [glow, line]) path.style.strokeDasharray = `${total} ${total}`;
    comet.style.strokeDasharray = `${COMET} ${total + COMET}`;
  }

  function lengthAt(y) {
    if (y <= anchors[0][0]) return 0;
    for (let i = 1; i < anchors.length; i++) {
      const [toY, to] = anchors[i];
      if (y > toY) continue;
      const [fromY, from] = anchors[i - 1];
      return from + (to - from) * (y - fromY) / (toY - fromY);
    }
    return total;
  }

  function pointAt(length) {
    let low = 0, high = lengths.length - 1;
    while (high - low > 1) {
      const middle = (low + high) >> 1;
      if (lengths[middle] < length) low = middle; else high = middle;
    }
    const part = clamp((length - lengths[low]) / (lengths[high] - lengths[low] || 1));
    return [points[low][0] + (points[high][0] - points[low][0]) * part, points[low][1] + (points[high][1] - points[low][1]) * part];
  }

  function paint(length) {
    for (const path of [glow, line]) path.style.strokeDashoffset = total - length;
    comet.style.strokeDashoffset = COMET - length;
    const [x, y] = pointAt(length);
    packet.style.transform = `translate3d(${x}px, ${y}px, 0)`;
    packet.classList.toggle("show", motion && length > 4 && length < total - 4);
    for (const node of nodes) node.element.classList.toggle("lit", length >= node.length - 1);
  }

  function update() {
    frame = 0;
    const scroll = scrollY;
    if (!motion) {
      paint(total);
      return;
    }
    const ending = clamp((scroll - (maxScroll - viewport)) / viewport);
    const target = lengthAt(scroll + viewport * (.62 + .38 * ending) - page.offsetTop);
    drawn += (target - drawn) * .18;
    if (Math.abs(target - drawn) < .5) drawn = target;
    paint(drawn);

    const progress = clamp((scroll - storyTop) / storySpan);
    const stage = Math.min(3, Math.floor(progress * 4));
    rail.style.setProperty("--p", clamp((progress * 4 - .5) / 3).toFixed(4));
    if (stage !== activeStage) {
      activeStage = stage;
      stages.forEach((item, index) => item.classList.toggle("on", index === stage));
      railItems.forEach((item, index) => item.classList.toggle("on", index <= stage));
    }

    const passing = (scroll + viewport - stackTop) / (viewport + stackHeight);
    if (passing > 0 && passing < 1) {
      for (const layer of layers) layer.style.transform = `translate3d(0, ${((.5 - passing) * layer.dataset.depth).toFixed(1)}px, 0)`;
    }

    words.forEach((word, index) => word.classList.toggle("on", scroll + viewport * .7 - wordTops[index] > (index % 6) * 14));

    if (drawn !== target) request();
  }

  function request() {
    if (!frame) frame = requestAnimationFrame(update);
  }

  function layout() {
    viewport = innerHeight;
    story.classList.toggle("pinned", motion && viewport >= 560);
    maxScroll = root.scrollHeight - viewport;
    storyTop = box(story).y + page.offsetTop;
    storySpan = Math.max(1, story.offsetHeight - viewport);
    const zone = box(stack);
    stackTop = zone.y + page.offsetTop;
    stackHeight = zone.height;
    wordTops = words.map(word => box(word).y + page.offsetTop);
    buildLine();
    moveSlider();
    if (!motion) {
      layers.forEach(layer => { layer.style.transform = ""; });
      words.forEach(word => word.classList.add("on"));
    }
    drawn = Math.min(drawn, total);
    request();
  }

  let pending = 0;
  const relayout = () => {
    cancelAnimationFrame(pending);
    pending = requestAnimationFrame(layout);
  };
  addEventListener("scroll", request, { passive: true });
  addEventListener("resize", relayout);
  new ResizeObserver(relayout).observe($("main"));
  document.fonts.ready.then(relayout);
  motionQuery.addEventListener("change", () => {
    motion = !motionQuery.matches;
    relayout();
  });
  layout();
})();
