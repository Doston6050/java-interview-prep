import { h, escapeHtml, richEl, toast, reducedMotion } from "./ui.js";

const SVG = "http://www.w3.org/2000/svg";
const JAVA_KEYWORDS = "abstract assert boolean break byte case catch char class const continue default do double else enum extends final finally float for goto if implements import instanceof int interface long native new package private protected public return short static strictfp super switch synchronized this throw throws transient try void volatile while var record sealed permits yield non-sealed true false null let function const async await of in typeof fun val when object";
const KEYWORD_SET = new Set(JAVA_KEYWORDS.split(" "));
const HIGHLIGHT = new Set(["java", "kotlin", "javascript", "js", "ts", "typescript", "groovy", "scala", "csharp", "c", "cpp"]);
const TOKEN = /(\/\/[^\n]*|\/\*[\s\S]*?\*\/)|("(?:[^"\\\n]|\\.)*"|'(?:[^'\\\n]|\\.)*')|(@[A-Za-z_]\w*)|\b(\d[\d_]*(?:\.\d+)?[lLfFdD]?)\b|\b([A-Za-z_]\w*)\b/g;
const COLORS = {
  primary: "var(--primary)",
  accent: "var(--accent)",
  muted: "var(--muted)",
  success: "var(--success)",
  danger: "var(--danger)",
  warning: "var(--warning)"
};

const CALLOUTS = {
  ANALOGY: { icon: "💡", label: "Oddiy o'xshatish" },
  MISTAKE: { icon: "⚠️", label: "Ko'p uchraydigan xato" },
  INTERVIEW: { icon: "🎯", label: "Intervyuda shunday javob bering" }
};

export const TEXT_TYPES = new Set(["TEXT", "ANALOGY", "MISTAKE", "INTERVIEW"]);

let uid = 0;

export function highlight(code, language) {
  if (!HIGHLIGHT.has((language || "java").toLowerCase())) {
    return escapeHtml(code);
  }
  let out = "";
  let last = 0;
  let m;
  TOKEN.lastIndex = 0;
  while ((m = TOKEN.exec(code)) !== null) {
    out += escapeHtml(code.slice(last, m.index));
    const text = escapeHtml(m[0]);
    if (m[1]) {
      out += "<span class=\"tok-com\">" + text + "</span>";
    } else if (m[2]) {
      out += "<span class=\"tok-str\">" + text + "</span>";
    } else if (m[3]) {
      out += "<span class=\"tok-ann\">" + text + "</span>";
    } else if (m[4]) {
      out += "<span class=\"tok-num\">" + text + "</span>";
    } else if (KEYWORD_SET.has(m[5])) {
      out += "<span class=\"tok-kw\">" + text + "</span>";
    } else if (/^[A-Z]/.test(m[5])) {
      out += "<span class=\"tok-type\">" + text + "</span>";
    } else {
      out += text;
    }
    last = TOKEN.lastIndex;
  }
  return out + escapeHtml(code.slice(last));
}

export function codeBlock(code, language, title, caption) {
  const copy = h("button", {
    type: "button",
    onclick: async () => {
      try {
        await navigator.clipboard.writeText(code);
        copy.textContent = "Nusxalandi";
        setTimeout(() => { copy.textContent = "Nusxa olish"; }, 1500);
      } catch {
        toast("Nusxa olib bo'lmadi", "error");
      }
    }
  }, "Nusxa olish");
  return h("figure", { class: "code-block", style: { margin: 0 } },
    h("div", { class: "code-head" }, h("span", null, title || (language || "java")), copy),
    h("pre", null, h("code", { html: highlight(code, language) })),
    caption ? h("figcaption", { class: "code-caption" }, caption) : null);
}

export function renderBlocks(blocks) {
  const wrap = h("div", { class: "blocks stagger" });
  (blocks || []).forEach((block, i) => {
    let el;
    if (block.type === "TEXT") {
      el = h("section", { class: "block block-text" }, block.title ? h("h3", null, block.title) : null, richEl(block.text));
    } else if (CALLOUTS[block.type]) {
      const c = CALLOUTS[block.type];
      el = h("aside", { class: "block callout callout-" + block.type.toLowerCase() },
        h("div", { class: "callout-head" }, h("span", { class: "callout-icon", "aria-hidden": "true" }, c.icon),
          h("span", null, block.title ? c.label + ": " + block.title : c.label)),
        richEl(block.text, "callout-body"));
    } else if (block.type === "CODE") {
      el = h("section", { class: "block" }, codeBlock(block.code, block.language, block.title, block.caption));
    } else if (block.type === "ANIMATION") {
      el = h("section", { class: "block" }, animation(block));
    }
    if (el) {
      el.style.setProperty("--i", String(Math.min(i, 12)));
      wrap.appendChild(el);
    }
  });
  return wrap;
}

function svg(tag, attrs) {
  const el = document.createElementNS(SVG, tag);
  for (const [k, v] of Object.entries(attrs || {})) {
    el.setAttribute(k, String(v));
  }
  return el;
}

function geometry(item) {
  return {
    x: item.x == null ? 10 : item.x,
    y: item.y == null ? 10 : item.y,
    w: item.w == null ? (item.kind === "label" ? 30 : 20) : item.w,
    h: item.h == null ? (item.kind === "label" ? 6 : 12) : item.h
  };
}

function containerIds(items) {
  const result = new Set();
  for (const outer of items) {
    if (outer.kind !== "box") {
      continue;
    }
    const o = geometry(outer);
    for (const inner of items) {
      if (inner === outer) {
        continue;
      }
      const i = geometry(inner);
      const cx = i.x + i.w / 2;
      const cy = i.y + i.h / 2;
      if (cx > o.x && cx < o.x + o.w && cy > o.y && cy < o.y + o.h && i.w * i.h < o.w * o.h) {
        result.add(outer.id);
        break;
      }
    }
  }
  return result;
}

function fontSize(label, w, hgt) {
  const len = Math.max(1, (label || "").length);
  return Math.max(1.8, Math.min(3.4, (w * 1.8) / len, hgt * 0.45));
}

const LABEL_FONT = 2.4;

function overlap(r, s) {
  const w = Math.min(r.x + r.w, s.x + s.w) - Math.max(r.x, s.x);
  const hh = Math.min(r.y + r.h, s.y + s.h) - Math.max(r.y, s.y);
  return w > 0 && hh > 0 ? w * hh : 0;
}

function labelBox(text, p1, p2, obstacles, placed) {
  const w = Math.max(4, String(text).length * LABEL_FONT * 0.56 + 2);
  const hgt = LABEL_FONT + 1.4;
  const dx = p2.x - p1.x;
  const dy = p2.y - p1.y;
  const len = Math.sqrt(dx * dx + dy * dy) || 1;
  let nx = -dy / len;
  let ny = dx / len;
  if (ny > 0 || (ny === 0 && nx > 0)) {
    nx = -nx;
    ny = -ny;
  }
  const reach = Math.abs(nx) * w / 2 + Math.abs(ny) * hgt / 2 + 1.3;
  const candidates = [];
  for (const t of [0.5, 0.4, 0.6, 0.3, 0.7]) {
    for (const side of [1, -1]) {
      for (const extra of [0, 2.5, 5]) {
        const d = side * (reach + extra);
        candidates.push({ x: p1.x + dx * t + nx * d - w / 2, y: p1.y + dy * t + ny * d - hgt / 2, w, h: hgt });
      }
    }
  }
  let best = candidates[0];
  let bestScore = Infinity;
  candidates.forEach((c, i) => {
    let score = i * 0.01;
    for (const o of obstacles) {
      score += overlap(c, o) * 10;
    }
    for (const o of placed) {
      score += overlap(c, o) * 10;
    }
    const out = Math.max(0, -c.x) + Math.max(0, c.x + c.w - 100) + Math.max(0, -c.y) + Math.max(0, c.y + c.h - 60);
    score += out * 20;
    if (score < bestScore) {
      bestScore = score;
      best = c;
    }
  });
  return best;
}

function edgePoint(g, kind, towardX, towardY) {
  const cx = g.x + g.w / 2;
  const cy = g.y + g.h / 2;
  const dx = towardX - cx;
  const dy = towardY - cy;
  if (dx === 0 && dy === 0) {
    return { x: cx, y: cy };
  }
  let t;
  if (kind === "circle") {
    t = 1 / Math.sqrt(Math.pow(dx / (g.w / 2), 2) + Math.pow(dy / (g.h / 2), 2));
  } else {
    t = Math.min(dx === 0 ? Infinity : (g.w / 2) / Math.abs(dx), dy === 0 ? Infinity : (g.h / 2) / Math.abs(dy));
  }
  t = Math.min(1, t);
  const pad = 0.9 / Math.sqrt(dx * dx + dy * dy);
  return { x: cx + dx * (t + pad), y: cy + dy * (t + pad) };
}

export function animation(block) {
  const id = "anim" + (++uid);
  const steps = block.steps || [];
  const root = svg("svg", { viewBox: "0 0 100 60", role: "img", "aria-label": block.title || "Animatsiya" });
  const defs = svg("defs");
  const marker = svg("marker", { id: id + "-head", viewBox: "0 0 10 10", refX: 8, refY: 5, markerWidth: 5, markerHeight: 5, orient: "auto-start-reverse" });
  marker.appendChild(svg("path", { d: "M0,0 L10,5 L0,10 z", fill: "var(--text-soft)" }));
  defs.appendChild(marker);
  const arrowLayer = svg("g");
  const shapeLayer = svg("g");
  root.append(defs, shapeLayer, arrowLayer);

  const shapes = new Map();
  const caption = h("div", { class: "anim-caption", "aria-live": "polite" });
  const dots = h("div", { class: "anim-dots", role: "tablist", "aria-label": "Qadamlar" });
  const prev = h("button", { class: "btn btn-ghost btn-sm", type: "button", "aria-label": "Oldingi qadam" }, "‹");
  const next = h("button", { class: "btn btn-ghost btn-sm", type: "button", "aria-label": "Keyingi qadam" }, "›");
  const play = h("button", { class: "btn btn-sm", type: "button" }, "▶ Boshlash");
  let current = -1;
  let timer = null;

  steps.forEach((_, i) => {
    dots.appendChild(h("button", {
      type: "button",
      role: "tab",
      "aria-label": "Qadam " + (i + 1),
      onclick: () => { stop(); show(i); }
    }));
  });

  function upsertShape(item, container) {
    const g = geometry(item);
    const color = COLORS[item.color] || COLORS.primary;
    let entry = shapes.get(item.id);
    const fresh = !entry || entry.kind !== item.kind;
    if (fresh) {
      if (entry) {
        entry.group.remove();
      }
      const group = svg("g", { class: "shape enter" });
      let body = null;
      if (item.kind === "box") {
        body = svg("rect", { rx: 2, "stroke-width": 0.5 });
      } else if (item.kind === "circle") {
        body = svg("ellipse", { "stroke-width": 0.5 });
      }
      const text = svg("text", { "text-anchor": "middle", "dominant-baseline": "central" });
      if (body) {
        group.appendChild(body);
      }
      group.appendChild(text);
      shapeLayer.appendChild(group);
      entry = { kind: item.kind, group, body, text };
      shapes.set(item.id, entry);
      entry.group.style.transform = "translate(" + g.x + "px," + g.y + "px)";
      requestAnimationFrame(() => requestAnimationFrame(() => entry.group.classList.remove("enter")));
    }
    entry.group.style.transform = "translate(" + g.x + "px," + g.y + "px)";
    if (item.kind === "box") {
      setGeom(entry.body, { width: g.w, height: g.h });
    } else if (item.kind === "circle") {
      setGeom(entry.body, { cx: g.w / 2, cy: g.h / 2, rx: g.w / 2, ry: g.h / 2 });
    }
    if (entry.body) {
      entry.body.style.fill = "color-mix(in srgb, " + color + " 20%, var(--surface))";
      entry.body.style.stroke = color;
    }
    entry.text.setAttribute("x", String(g.w / 2));
    const size = container ? fontSize(item.label, g.w, 8) : fontSize(item.label, g.w, g.h);
    entry.text.setAttribute("y", String(container ? size * 0.5 + 1.6 : g.h / 2));
    entry.text.style.fontSize = size + "px";
    entry.text.style.fill = item.kind === "label" ? color : "var(--text)";
    entry.text.style.fontWeight = item.kind === "label" ? "700" : "600";
    entry.text.textContent = item.label || "";
    entry.geom = g;
  }

  function setGeom(el, values) {
    for (const [k, v] of Object.entries(values)) {
      el.setAttribute(k, String(v));
      el.style[k] = v + "px";
    }
  }

  function drawArrows(items, byId) {
    Array.from(arrowLayer.children).forEach(el => {
      el.classList.add("enter");
      setTimeout(() => el.remove(), 300);
    });
    const containers = containerIds([...byId.values()]);
    const obstacles = [];
    for (const item of byId.values()) {
      const g = geometry(item);
      if (containers.has(item.id)) {
        obstacles.push({ x: g.x - 1, y: g.y - 1, w: g.w + 2, h: 2 }, { x: g.x - 1, y: g.y + g.h - 1, w: g.w + 2, h: 2 }, { x: g.x - 1, y: g.y - 1, w: 2, h: g.h + 2 }, { x: g.x + g.w - 1, y: g.y - 1, w: 2, h: g.h + 2 }, { x: g.x, y: g.y, w: g.w, h: 8 });
      } else {
        obstacles.push(g);
      }
    }
    const placed = [];
    for (const item of items) {
      if (item.kind !== "arrow") {
        continue;
      }
      const from = byId.get(item.from);
      const to = byId.get(item.to);
      if (!from || !to) {
        continue;
      }
      const a = geometry(from);
      const b = geometry(to);
      const p1 = edgePoint(a, from.kind, b.x + b.w / 2, b.y + b.h / 2);
      const p2 = edgePoint(b, to.kind, a.x + a.w / 2, a.y + a.h / 2);
      const color = COLORS[item.color] || "var(--text-soft)";
      const group = svg("g", { class: "arrow enter" });
      const line = svg("line", { x1: p1.x, y1: p1.y, x2: p2.x, y2: p2.y, "stroke-width": 0.6, "marker-end": "url(#" + id + "-head)" });
      line.style.stroke = color;
      group.appendChild(line);
      if (item.label) {
        const box = labelBox(item.label, p1, p2, obstacles, placed);
        placed.push(box);
        const pill = svg("rect", { x: box.x, y: box.y, width: box.w, height: box.h, rx: box.h / 2, class: "arrow-pill" });
        pill.style.stroke = color;
        const label = svg("text", { x: box.x + box.w / 2, y: box.y + box.h / 2, "text-anchor": "middle", "dominant-baseline": "central" });
        label.style.fontSize = LABEL_FONT + "px";
        label.style.fill = "var(--text)";
        label.textContent = item.label;
        group.append(pill, label);
      }
      arrowLayer.appendChild(group);
      requestAnimationFrame(() => requestAnimationFrame(() => group.classList.remove("enter")));
    }
  }

  function show(index) {
    if (!steps.length) {
      return;
    }
    current = Math.max(0, Math.min(steps.length - 1, index));
    const step = steps[current];
    const items = step.items || [];
    const byId = new Map(items.filter(i => i.kind !== "arrow").map(i => [i.id, i]));
    for (const [key, entry] of shapes) {
      if (!byId.has(key)) {
        entry.group.classList.add("enter");
        shapes.delete(key);
        setTimeout(() => entry.group.remove(), 450);
      }
    }
    const containers = containerIds([...byId.values()]);
    byId.forEach(item => upsertShape(item, containers.has(item.id)));
    byId.forEach((_, id) => {
      const entry = shapes.get(id);
      if (entry) {
        shapeLayer.appendChild(entry.group);
      }
    });
    drawArrows(items, byId);
    caption.textContent = (current + 1) + "/" + steps.length + " — " + step.caption;
    Array.from(dots.children).forEach((dot, i) => {
      dot.classList.toggle("on", i === current);
      dot.setAttribute("aria-selected", i === current ? "true" : "false");
    });
    prev.disabled = current === 0;
    next.disabled = current === steps.length - 1;
    if (!timer && steps.length > 1) {
      play.textContent = current >= steps.length - 1 ? "↺ Qaytadan" : current === 0 ? "▶ Boshlash" : "▶ Davom etish";
    }
  }

  function stop() {
    if (timer) {
      clearInterval(timer);
      timer = null;
    }
    play.textContent = current >= steps.length - 1 ? "↺ Qaytadan" : current === 0 ? "▶ Boshlash" : "▶ Davom etish";
  }

  function start() {
    if (current >= steps.length - 1) {
      show(0);
    }
    play.textContent = "❚❚ To'xtatish";
    timer = setInterval(() => {
      if (!el.isConnected || current >= steps.length - 1) {
        stop();
        return;
      }
      show(current + 1);
      document.dispatchEvent(new Event("jip:activity"));
      if (current >= steps.length - 1) {
        stop();
      }
    }, reducedMotion() ? 4500 : 3200);
  }

  prev.addEventListener("click", () => { stop(); show(current - 1); });
  next.addEventListener("click", () => { stop(); show(current + 1); });
  play.addEventListener("click", () => (timer ? stop() : start()));

  const el = h("figure", { class: "anim", style: { margin: 0 } },
    h("div", { class: "anim-head" }, block.title),
    h("div", { class: "anim-stage" }, root),
    caption,
    h("div", { class: "anim-controls" }, prev, dots, next, play),
    block.caption ? h("figcaption", { class: "anim-note" }, block.caption) : null);
  show(0);
  if (steps.length <= 1) {
    play.disabled = true;
  }
  return el;
}
