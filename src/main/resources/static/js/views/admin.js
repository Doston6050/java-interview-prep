import { api } from "../api.js";
import { h, skeleton, busy, toast, formatDate, fill } from "../ui.js";
import { renderBlocks } from "../blocks.js";
import { providerLabel } from "./question.js";

export async function adminView(ctx) {
  ctx.el.appendChild(skeleton(5));
  const [providers, job] = await Promise.all([api.get("/api/admin/ai/status"), api.get("/api/admin/content/job")]);
  if (!ctx.alive()) {
    return;
  }

  const importBtn = h("button", { class: "btn", type: "button" }, "Savollarni qayta import qilish");
  const importInfo = h("p", { class: "muted small" });
  importBtn.addEventListener("click", async () => {
    busy(importBtn, true, "Import qilinmoqda...");
    try {
      const r = await api.post("/api/admin/import");
      importInfo.textContent = r.modules + " modul, " + r.lessons + " dars, " + r.questions + " savol import qilindi.";
      toast("Import tugadi", "ok");
    } catch (err) {
      toast(err.message, "error");
    } finally {
      busy(importBtn, false);
    }
  });

  const clock = iso => new Date(iso).toLocaleTimeString("uz-UZ", { hour: "2-digit", minute: "2-digit" });
  const stateCell = p => {
    if (p.state === "NO_KEY") {
      return h("span", { class: "pill" }, "kalit yo'q");
    }
    if (p.state === "DISABLED") {
      return h("span", { class: "pill bad", title: p.reason || "" }, "o'chirilgan: " + (p.reason || "xato"));
    }
    if (p.state === "COOLING") {
      return h("span", { class: "pill mid", title: formatDate(p.coolingDownUntil) }, (p.reason || "kutmoqda") + ", " + clock(p.coolingDownUntil) + " gacha");
    }
    return h("span", { class: "pill good" }, "faol");
  };
  const lastUsed = providers.find(p => p.lastUsed);
  const rows = providers.map(p => h("tr", null,
    h("td", null, providerLabel(p.name)),
    h("td", null, stateCell(p)),
    h("td", null, p.lastUsed ? h("strong", null, "oxirgi javob" + (p.lastModel ? " (" + p.lastModel + ")" : "")) : "")));
  const lastInfo = h("p", { class: "muted small" }, lastUsed
    ? "Oxirgi javobni " + providerLabel(lastUsed.name) + " berdi, " + formatDate(lastUsed.lastUsedAt) + "."
    : "Server ishga tushgandan beri AI hali javob bermagan.");

  const jobBox = h("div");
  const startBtn = h("button", { class: "btn", type: "button" }, "Yetishmagan tushuntirishlarni yaratish");
  let timer = null;
  const renderJob = state => {
    const percent = state.total ? Math.round(((state.done + state.failed) * 100) / state.total) : 0;
    fill(jobBox,
      h("p", null, state.running ? "Ishlamoqda: " : "Holat: ",
        state.done + " tayyor, " + state.failed + " xato, jami " + state.total),
      state.total ? h("div", { class: "progress" }, h("span", { style: { width: percent + "%" } })) : null,
      state.lastError ? h("p", { class: "error-text" }, "Oxirgi xato: " + state.lastError) : null,
      state.finishedAt ? h("p", { class: "muted small" }, "Tugagan: " + formatDate(state.finishedAt)) : null);
    startBtn.disabled = state.running;
    if (state.running && !timer) {
      timer = setInterval(poll, 3000);
    }
    if (!state.running && timer) {
      clearInterval(timer);
      timer = null;
    }
  };
  const poll = async () => {
    if (!ctx.alive()) {
      clearInterval(timer);
      timer = null;
      return;
    }
    try {
      renderJob(await api.get("/api/admin/content/job"));
    } catch {
      return;
    }
  };
  startBtn.addEventListener("click", async () => {
    try {
      renderJob(await api.post("/api/admin/content/generate-missing"));
      toast("Fon generatsiyasi boshlandi", "ok");
    } catch (err) {
      toast(err.message, "error");
    }
  });
  renderJob(job);

  fill(ctx.el,
    h("h1", null, "Admin panel"),
    h("section", { class: "card" }, h("h2", null, "AI provayderlar"),
      h("table", { class: "table" }, h("thead", null, h("tr", null, h("th", null, "Provayder"), h("th", null, "Holat"), h("th", null, ""))), h("tbody", null, rows)), lastInfo),
    h("section", { class: "card" }, h("h2", null, "Dars tushuntirishlari"),
      h("p", { class: "muted" }, "Har bir dars tushuntirishi AI orqali bir marta yaratiladi va bazada saqlanadi. Alohida darsni tahrirlash uchun dars sahifasidagi \"Tahrirlash\" tugmasini bosing."),
      startBtn, jobBox),
    h("section", { class: "card" }, h("h2", null, "Savollar bazasi"),
      h("p", { class: "muted" }, "questions/ papkasidagi .md fayllardan modul, dars va savollarni qayta yuklaydi."),
      importBtn, importInfo));
}

export async function adminLessonView(ctx) {
  const id = ctx.params[0];
  ctx.el.appendChild(skeleton(6));
  const lesson = await api.get("/api/lessons/" + id);
  let content = null;
  try {
    content = await api.get("/api/lessons/" + id + "/content");
  } catch (err) {
    if (err.status !== 404) {
      throw err;
    }
  }
  if (!ctx.alive()) {
    return;
  }
  const editor = h("textarea", { class: "code-input", spellcheck: "false", "aria-label": "Bloklar (JSON)" });
  const preview = h("div");
  const meta = h("p", { class: "muted small" });
  const error = h("p", { class: "error-text", role: "alert" });

  const load = c => {
    content = c;
    editor.value = c ? JSON.stringify(c.blocks, null, 2) : JSON.stringify([{ type: "TEXT", title: lesson.title, text: "" }], null, 2);
    meta.textContent = c ? "Holat: " + c.status + " · versiya " + c.version + (c.provider ? " · " + c.provider : "") + (c.editedByAdmin ? " · admin tahrirlagan (fayldan yangilanmaydi)" : "") + " · " + formatDate(c.updatedAt) : "Tushuntirish hali yo'q";
    renderPreview();
  };

  const parse = () => {
    try {
      const blocks = JSON.parse(editor.value);
      if (!Array.isArray(blocks)) {
        throw new Error("JSON massiv bo'lishi kerak");
      }
      error.textContent = "";
      return blocks;
    } catch (err) {
      error.textContent = "JSON xato: " + err.message;
      return null;
    }
  };

  function renderPreview() {
    const blocks = parse();
    if (blocks) {
      fill(preview, renderBlocks(blocks));
    }
  }

  const previewBtn = h("button", { class: "btn btn-ghost", type: "button", onclick: renderPreview }, "Ko'rib chiqish");
  const saveBtn = h("button", { class: "btn", type: "button" }, "Saqlash");
  const genBtn = h("button", { class: "btn btn-ghost", type: "button" }, content ? "AI bilan qayta yaratish" : "AI bilan yaratish");
  const importBtn = h("button", { class: "btn btn-ghost", type: "button" }, "Fayldan qayta yuklash");
  const voice = h("select", { style: { width: "auto" }, "aria-label": "Ovoz" });
  const audioBtn = h("button", { class: "btn btn-ghost", type: "button" }, "Audio yaratish");

  saveBtn.addEventListener("click", async () => {
    const blocks = parse();
    if (!blocks) {
      return;
    }
    busy(saveBtn, true, "Saqlanmoqda...");
    try {
      load(await api.put("/api/admin/lessons/" + id + "/content", { blocks }));
      toast("Saqlandi", "ok");
    } catch (err) {
      error.textContent = err.message;
    } finally {
      busy(saveBtn, false);
    }
  });

  genBtn.addEventListener("click", async () => {
    if (content && !confirm("Joriy tushuntirish AI yozgan yangi matn bilan almashtiriladi. Davom etasizmi?")) {
      return;
    }
    busy(genBtn, true, "AI yozmoqda...");
    try {
      load(await api.post("/api/admin/lessons/" + id + "/content/generate"));
      toast("Yangi tushuntirish yaratildi", "ok");
    } catch (err) {
      toast(err.message, "error");
    } finally {
      busy(genBtn, false);
    }
  });

  importBtn.addEventListener("click", async () => {
    if (content && content.editedByAdmin && !confirm("Admin tahriri lessons/ papkasidagi fayl matni bilan almashtiriladi. Davom etasizmi?")) {
      return;
    }
    busy(importBtn, true, "Yuklanmoqda...");
    try {
      load(await api.post("/api/admin/lessons/" + id + "/content/import"));
      toast("Fayldan yuklandi", "ok");
    } catch (err) {
      toast(err.message, "error");
    } finally {
      busy(importBtn, false);
    }
  });

  audioBtn.addEventListener("click", async () => {
    busy(audioBtn, true, "Audio yaratilmoqda...");
    try {
      const status = await api.post("/api/admin/lessons/" + id + "/audio/generate?voice=" + encodeURIComponent(voice.value));
      toast(status.ready ? "Audio tayyor" : "Audio yaratilmadi", status.ready ? "ok" : "error");
    } catch (err) {
      toast(err.message, "error");
    } finally {
      busy(audioBtn, false);
    }
  });

  try {
    const status = await api.get("/api/lessons/" + id + "/audio/status");
    status.voices.forEach(v => voice.appendChild(h("option", { value: v, selected: v === status.voice }, v)));
    audioBtn.disabled = !status.canGenerate && !status.ready;
  } catch {
    audioBtn.disabled = true;
  }

  load(content);
  fill(ctx.el,
    h("nav", { class: "breadcrumbs" }, h("a", { href: "#/admin" }, "Admin"), "›", h("a", { href: "#/lessons/" + id }, lesson.title)),
    h("h1", null, "Tushuntirishni tahrirlash"),
    h("p", null, lesson.moduleTitle + " › " + lesson.orderNo + ". " + lesson.title),
    meta,
    h("section", { class: "card" },
      h("p", { class: "muted small" }, "Bloklar: TEXT (title, text), ANALOGY / MISTAKE / INTERVIEW (title, text), CODE (title, language, code, caption), ANIMATION (title, caption, steps[caption, items]). Animatsiya maydoni 100×60; items: box, circle, label (x, y, w, h), arrow (from, to); ranglar: primary, accent, muted, success, danger, warning."),
      editor, error,
      h("div", { class: "row" }, saveBtn, previewBtn, importBtn, genBtn, h("span", { class: "spacer" }), voice, audioBtn)),
    h("section", { class: "card" }, h("h2", null, "Ko'rinishi"), preview));
}
