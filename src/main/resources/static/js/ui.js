export const reducedMotion = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;

export function h(tag, attrs, ...children) {
  const el = document.createElement(tag);
  if (attrs) {
    for (const [key, value] of Object.entries(attrs)) {
      if (value === null || value === undefined || value === false) {
        continue;
      }
      if (key === "class") {
        el.className = value;
      } else if (key === "html") {
        el.innerHTML = value;
      } else if (key === "style" && typeof value === "object") {
        for (const [prop, v] of Object.entries(value)) {
          if (prop.startsWith("--")) {
            el.style.setProperty(prop, v);
          } else {
            el.style[prop] = v;
          }
        }
      } else if (key.startsWith("on") && typeof value === "function") {
        el.addEventListener(key.slice(2).toLowerCase(), value);
      } else if (value === true) {
        el.setAttribute(key, "");
      } else {
        el.setAttribute(key, value);
      }
    }
  }
  append(el, children);
  return el;
}

function append(el, children) {
  for (const child of children) {
    if (child === null || child === undefined || child === false) {
      continue;
    }
    if (Array.isArray(child)) {
      append(el, child);
    } else if (child instanceof Node) {
      el.appendChild(child);
    } else {
      el.appendChild(document.createTextNode(String(child)));
    }
  }
}

export function escapeHtml(value) {
  return String(value == null ? "" : value)
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function inline(text) {
  const parts = String(text == null ? "" : text).split(/(`[^`\n]+`)/g);
  return parts.map(part => {
    if (part.length > 1 && part.startsWith("`") && part.endsWith("`")) {
      return "<code class=\"inline\">" + escapeHtml(part.slice(1, -1)) + "</code>";
    }
    return escapeHtml(part)
      .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
      .replace(/(^|[\s(])\*([^*\s][^*]*)\*/g, "$1<em>$2</em>");
  }).join("");
}

const LIST_ITEM = /^\s*([-*•]|\d+[.)])\s+/;

export function rich(text) {
  const out = [];
  const paragraphs = String(text == null ? "" : text).replace(/\r/g, "").split(/\n{2,}/);
  for (const para of paragraphs) {
    const lines = para.split("\n").filter(l => l.trim() !== "");
    if (!lines.length) {
      continue;
    }
    let run = [];
    let listRun = false;
    const flush = () => {
      if (!run.length) {
        return;
      }
      if (listRun) {
        const tag = /^\s*\d/.test(run[0]) ? "ol" : "ul";
        out.push("<" + tag + ">" + run.map(l => "<li>" + inline(l.replace(LIST_ITEM, "")) + "</li>").join("") + "</" + tag + ">");
      } else {
        out.push("<p>" + run.map(inline).join("<br>") + "</p>");
      }
      run = [];
    };
    for (const line of lines) {
      const isItem = LIST_ITEM.test(line);
      if (run.length && isItem !== listRun) {
        flush();
      }
      listRun = isItem;
      run.push(line);
    }
    flush();
  }
  return out.join("");
}

export function richEl(text, cls) {
  return h("div", { class: cls || "", html: rich(text) });
}

export function toast(message, type) {
  const box = document.getElementById("toasts");
  const el = h("div", { class: "toast " + (type || "") }, message);
  box.appendChild(el);
  setTimeout(() => {
    el.classList.add("out");
    setTimeout(() => el.remove(), 320);
  }, type === "error" ? 5000 : 3000);
}

export function skeleton(lines) {
  return h("div", { class: "card", "aria-busy": "true" },
    Array.from({ length: lines || 4 }, (_, i) => h("div", { class: "skeleton", style: { width: (95 - i * 12) + "%" } })));
}

export function scoreClass(score) {
  if (score == null) {
    return "";
  }
  return score >= 8 ? "good" : score >= 5 ? "mid" : "bad";
}

export function scoreColor(score) {
  return score >= 8 ? "var(--success)" : score >= 5 ? "var(--warning)" : "var(--danger)";
}

export function scorePill(score, suffix) {
  if (score == null) {
    return h("span", { class: "pill" }, "—");
  }
  return h("span", { class: "pill " + scoreClass(score) }, score + (suffix || "/10"));
}

export function progressBar(percent, label) {
  const fill = h("span");
  const bar = h("div", {
    class: "progress",
    role: "progressbar",
    "aria-valuemin": "0",
    "aria-valuemax": "100",
    "aria-valuenow": String(percent),
    "aria-label": label || "Progress"
  }, fill);
  requestAnimationFrame(() => requestAnimationFrame(() => {
    fill.style.width = Math.max(0, Math.min(100, percent)) + "%";
  }));
  return bar;
}

export function countUp(el, target, duration, decimals) {
  const digits = decimals || 0;
  if (reducedMotion() || !target) {
    el.textContent = Number(target || 0).toFixed(digits);
    return;
  }
  const start = performance.now();
  const total = duration || 900;
  const frame = now => {
    const t = Math.min(1, (now - start) / total);
    const eased = 1 - Math.pow(1 - t, 3);
    el.textContent = (target * eased).toFixed(digits);
    if (t < 1) {
      requestAnimationFrame(frame);
    }
  };
  requestAnimationFrame(frame);
}

export function scoreRing(score) {
  const r = 50;
  const c = 2 * Math.PI * r;
  const ns = "http://www.w3.org/2000/svg";
  const svg = document.createElementNS(ns, "svg");
  svg.setAttribute("viewBox", "0 0 120 120");
  svg.setAttribute("aria-hidden", "true");
  const track = document.createElementNS(ns, "circle");
  const bar = document.createElementNS(ns, "circle");
  for (const circle of [track, bar]) {
    circle.setAttribute("cx", "60");
    circle.setAttribute("cy", "60");
    circle.setAttribute("r", String(r));
  }
  track.setAttribute("class", "track");
  bar.setAttribute("class", "bar");
  bar.style.stroke = scoreColor(score);
  bar.style.strokeDasharray = String(c);
  bar.style.strokeDashoffset = String(c);
  svg.append(track, bar);
  const num = h("span", null, "0");
  const wrap = h("div", { class: "score-ring", role: "img", "aria-label": "Ball: " + score + " / 10" },
    svg, h("div", { class: "value" }, h("div", null, num, h("small", null, "/10"))));
  requestAnimationFrame(() => requestAnimationFrame(() => {
    bar.style.strokeDashoffset = String(c * (1 - score / 10));
    countUp(num, score, 1100);
    if (score >= 8 && !reducedMotion()) {
      setTimeout(() => wrap.classList.add("celebrate"), 1100);
    }
  }));
  return wrap;
}

export function stagger(container) {
  container.classList.add("stagger");
  Array.from(container.children).forEach((child, i) => child.style.setProperty("--i", String(Math.min(i, 20))));
  return container;
}

export function formatDate(value) {
  if (!value) {
    return "";
  }
  return new Date(value).toLocaleString("uz-UZ", { day: "2-digit", month: "2-digit", year: "numeric", hour: "2-digit", minute: "2-digit" });
}

export function relativeDue(value) {
  const diff = new Date(value).getTime() - Date.now();
  if (diff <= 0) {
    return "hozir";
  }
  const days = Math.ceil(diff / 86400000);
  return days + " kundan keyin";
}

export function busy(button, on, label) {
  if (on) {
    button.dataset.label = button.textContent;
    button.disabled = true;
    button.replaceChildren(h("span", { class: "spinner", "aria-hidden": "true" }), " " + (label || "Kuting..."));
  } else {
    button.disabled = false;
    button.textContent = button.dataset.label || button.textContent;
  }
}

export function fill(el, ...children) {
  el.replaceChildren();
  append(el, children);
  return el;
}

export function formatDay(value) {
  if (!value) {
    return "";
  }
  const d = new Date(value);
  return String(d.getDate()).padStart(2, "0") + "." + String(d.getMonth() + 1).padStart(2, "0") + "." + d.getFullYear();
}

function initialOf(user) {
  const source = (user && (user.fullName || user.email)) || "?";
  return source.trim().charAt(0).toUpperCase() || "?";
}

export function paintAvatar(el, user) {
  const letter = initialOf(user);
  el.replaceChildren(document.createTextNode(letter));
  el.classList.remove("has-img");
  if (user && user.avatarUrl && /^https:\/\//.test(user.avatarUrl)) {
    const img = h("img", { src: user.avatarUrl, alt: "", referrerpolicy: "no-referrer", loading: "lazy" });
    img.addEventListener("load", () => {
      el.replaceChildren(img);
      el.classList.add("has-img");
    });
  }
  return el;
}

export function avatar(user, cls) {
  return paintAvatar(h("span", { class: "avatar" + (cls ? " " + cls : ""), "aria-hidden": "true" }), user);
}

export function passwordField(label, name, autocomplete) {
  const id = "pf-" + name;
  const input = h("input", { id, name, type: "password", autocomplete, required: true, maxlength: 72 });
  const toggle = h("button", { type: "button", class: "pw-toggle", "aria-label": "Parolni ko'rsatish", "aria-pressed": "false", "aria-controls": id }, "👁");
  toggle.addEventListener("click", () => {
    const show = input.type === "password";
    input.type = show ? "text" : "password";
    toggle.setAttribute("aria-pressed", String(show));
    toggle.setAttribute("aria-label", show ? "Parolni yashirish" : "Parolni ko'rsatish");
    toggle.classList.toggle("on", show);
  });
  return h("div", { class: "field" }, h("label", { for: id }, label), h("div", { class: "pw-wrap" }, input, toggle));
}
