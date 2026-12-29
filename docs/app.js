const REPO_SLUG = "JV457/FuitePulse";
const FALLBACK_APK_URL = `https://github.com/${REPO_SLUG}/releases/latest/download/FuitePulse-v1.5.0-signed.apk`;

const STATE = {
  data: null,
  tab: "live",
  liveQuery: "",
  liveCategory: "ALL",
  onlyBreaches: false,
  historyQuery: "",
  era: "ALL",
  oldestFirst: false,
  historyLimit: 50,
  openItem: null,
  showOriginal: false,
  latestRelease: null,
  allReleases: [],
};

const CATEGORIES = [
  { id: "ALL", label: "Tout" },
  { id: "VERIFIED_BREACHES", label: "Fuites confirmées" },
  { id: "FRANCE", label: "France" },
  { id: "RANSOMWARE", label: "Rançongiciels" },
  { id: "OFFICIAL", label: "Officiel & UE" },
  { id: "PRESS", label: "Presse Cyber" },
];

const ERAS = [
  { id: "ALL", label: "1971–2026", min: 1970, max: 2026 },
  { id: "2026", label: "2026", min: 2026, max: 2026 },
  { id: "2025", label: "2025", min: 2025, max: 2025 },
  { id: "2024", label: "2024", min: 2024, max: 2024 },
  { id: "2020_2023", label: "2020–2023", min: 2020, max: 2023 },
  { id: "2010_2019", label: "2010–2019", min: 2010, max: 2019 },
  { id: "2000_2009", label: "2000–2009", min: 2000, max: 2009 },
  { id: "1971_1999", label: "1971–1999", min: 1970, max: 1999 },
];

const SEV_META = {
  CRITICAL: { label: "CRITIQUE", cls: "tag-coral" },
  HIGH: { label: "ÉLEVÉE", cls: "tag-amber" },
  MEDIUM: { label: "ALERTE", cls: "tag-cyan" },
  INFO: { label: "VEILLE", cls: "tag-violet" },
};

const CAT_LABEL = {
  VERIFIED_BREACHES: "Fuites confirmées",
  FRANCE: "France",
  RANSOMWARE: "Rançongiciels",
  OFFICIAL: "Officiel & UE",
  PRESS: "Presse Cyber",
  HISTORY: "Archives 1971–2026",
};

function esc(s) {
  return String(s || "")
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function fmtShortDate(ms) {
  if (!ms) return "—";
  return new Intl.DateTimeFormat("fr-FR", { day: "2-digit", month: "short", year: "numeric", timeZone: "UTC" }).format(new Date(ms));
}

function fmtFullDate(ms) {
  if (!ms) return "Date inconnue";
  return new Intl.DateTimeFormat("fr-FR", { day: "numeric", month: "long", year: "numeric", timeZone: "UTC" }).format(new Date(ms));
}

function fmtSizeMo(bytes) {
  if (!bytes) return "";
  return `${(bytes / (1024 * 1024)).toFixed(1).replace(".", ",")} Mo`;
}

function fmtCount(n) {
  if (!n) return "";
  if (n >= 1e9) return `${(n / 1e9).toFixed(1).replace(".", ",")} Md comptes`;
  if (n >= 1e6) return `${(n / 1e6).toFixed(1).replace(".", ",")} M comptes`;
  if (n >= 1e3) return `${Math.round(n / 1e3)} K comptes`;
  return `${n} comptes`;
}

function getYear(ms) {
  return ms ? new Date(ms).getUTCFullYear() : 2026;
}

/**
 * Cherche automatiquement la toute dernière release sur GitHub et branche tous les boutons
 * sur le téléchargement direct du fichier APK signé.
 */
async function loadLatestGitHubRelease() {
  try {
    const resp = await fetch(`https://api.github.com/repos/${REPO_SLUG}/releases?per_page=15`, {
      headers: { Accept: "application/vnd.github+json" },
    });
    if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
    const releases = await resp.json();
    STATE.allReleases = Array.isArray(releases) ? releases : [];

    // Prendre la dernière release stable contenant un .apk
    const latest = STATE.allReleases.find(r => !r.draft && !r.prerelease && (r.assets || []).some(a => a.name.endsWith(".apk")))
      || STATE.allReleases[0];

    if (latest) {
      const apkAsset = (latest.assets || []).find(a => a.name.endsWith(".apk"));
      const apkUrl = apkAsset ? apkAsset.browser_download_url : FALLBACK_APK_URL;
      const sizeTxt = apkAsset ? fmtSizeMo(apkAsset.size) : "";
      const tag = latest.tag_name || "v1.4.0";

      STATE.latestRelease = { tag, apkUrl, sizeTxt, htmlUrl: latest.html_url, assetName: apkAsset ? apkAsset.name : "FuitePulse.apk" };

      const headerBtn = document.getElementById("headerDownloadBtn");
      const headerLbl = document.getElementById("headerDownloadLabel");
      headerBtn.href = apkUrl;
      headerBtn.setAttribute("download", STATE.latestRelease.assetName);
      headerLbl.textContent = `⬇ ${tag}`;

      const mainBtn = document.getElementById("mainDownloadApkBtn");
      const mainLbl = document.getElementById("mainDownloadApkLabel");
      mainBtn.href = apkUrl;
      mainBtn.setAttribute("download", STATE.latestRelease.assetName);
      mainLbl.textContent = sizeTxt
        ? `⬇ Télécharger FuitePulse ${tag} (${sizeTxt})`
        : `⬇ Télécharger FuitePulse ${tag}`;

      const aabBtn = document.getElementById("mainDownloadAabBtn");
      aabBtn.href = latest.html_url;

      document.getElementById("latestVersionHeading").textContent = `FuitePulse Android ${tag} (Dernière version)`;
      document.getElementById("latestVersionDesc").textContent =
        latest.body || "Dernière version signée prête à être téléchargée directement sur votre téléphone Android.";
    }

    renderReleasesList();
  } catch (_err) {
    // Secours propre si l'API GitHub est limitée
    document.getElementById("latestVersionHeading").textContent = "FuitePulse Android (Dernière version)";
    document.getElementById("latestVersionDesc").textContent =
      "Téléchargement direct de la dernière version signée (APK v2/v3, 1,6 Mo, 21 sources vérifiées).";
    document.getElementById("allReleasesList").innerHTML = `
      <a class="pill-btn pill-btn-outline-cyan full-w" href="https://github.com/${REPO_SLUG}/releases" target="_blank" rel="noopener">
        📦 Consulter toutes les versions sur GitHub
      </a>
    `;
  }
}

function renderReleasesList() {
  const box = document.getElementById("allReleasesList");
  if (!STATE.allReleases.length) return;
  box.innerHTML = STATE.allReleases.map((rel, idx) => {
    const apk = (rel.assets || []).find(a => a.name.endsWith(".apk"));
    const dateTxt = rel.published_at ? fmtShortDate(Date.parse(rel.published_at)) : "";
    const sizeTxt = apk ? fmtSizeMo(apk.size) : "";
    return `
      <div class="release-row">
        <div class="release-info">
          <div class="release-title">${esc(rel.tag_name)} ${idx === 0 ? '<span class="pill-tag tag-emerald">Dernière</span>' : ""}</div>
          <div class="release-meta">${esc(rel.name || rel.tag_name)}${dateTxt ? ` • ${esc(dateTxt)}` : ""}${sizeTxt ? ` • ${esc(sizeTxt)}` : ""}</div>
        </div>
        ${apk ? `<a class="pill-btn ${idx === 0 ? "pill-btn-cyan" : "pill-btn-ghost"} pill-btn-sm" href="${esc(apk.browser_download_url)}" download="${esc(apk.name)}">⬇ Télécharger APK</a>` : ""}
      </div>
    `;
  }).join("");
}

function renderVisual(item, extraCls = "") {
  const sev = SEV_META[item.severity] || SEV_META.MEDIUM;
  const img = item.imageUrl || item.fallbackLogoUrl;
  let inner = "";
  if (img && item.isLogoImage) {
    inner = `<div class="logo-medallion"><img src="${esc(img)}" alt="${esc(item.title)}" loading="lazy" onerror="this.parentElement.innerHTML='🛡️'"></div>`;
  } else if (img) {
    inner = `<img class="photo" src="${esc(img)}" alt="${esc(item.title)}" loading="lazy" onerror="this.remove()"><div class="photo-scrim"></div>`;
  } else {
    inner = `<div class="logo-medallion">🛡️</div>`;
  }
  return `
    <div class="card-visual ${extraCls}">
      ${inner}
      <div class="visual-top-bar">
        <span class="pill-tag tag-dark ${sev.cls}">${sev.label}</span>
        <span class="pill-tag tag-dark">${esc(item.sourceShortName)}</span>
      </div>
    </div>
  `;
}

function renderBreachCard(item) {
  const pills = [];
  if (item.affectedCount) pills.push(`<span class="pill-tag tag-coral">👥 ${esc(fmtCount(item.affectedCount))}</span>`);
  if (item.countryOrTag) pills.push(`<span class="pill-tag tag-cyan">${esc(item.countryOrTag)}</span>`);
  (item.dataClasses || []).slice(0, 3).forEach(dc => pills.push(`<span class="pill-tag tag-soft">${esc(dc)}</span>`));
  if ((item.dataClasses || []).length > 3) pills.push(`<span class="pill-tag tag-soft">+${item.dataClasses.length - 3}</span>`);

  return `
    <article class="breach-card" data-id="${esc(item.id)}">
      ${renderVisual(item)}
      <div class="card-body">
        <h3 class="card-title">${esc(item.title)}</h3>
        <p class="card-summary">${esc(item.summary)}</p>
        ${pills.length ? `<div class="pill-row-wrap">${pills.join("")}</div>` : ""}
        <div class="card-footer">
          <span class="date-pill">📅 ${esc(fmtShortDate(item.breachDateMillis || item.publishedAtMillis))}</span>
          <div class="pill-row-wrap">
            ${item.isTranslated ? `<span class="pill-tag tag-cyan">FR</span>` : ""}
            ${item.isVerified ? `<span class="pill-tag tag-emerald">✓</span>` : ""}
            <span class="read-pill">Lire →</span>
          </div>
        </div>
      </div>
    </article>
  `;
}

function renderLive() {
  if (!STATE.data) return;
  const chipsEl = document.getElementById("liveChips");
  chipsEl.innerHTML = [
    `<button class="chip coral ${STATE.onlyBreaches ? "active" : ""}" data-only-breaches="1">${STATE.onlyBreaches ? "Fuites seules ✓" : "Fuites seules"}</button>`,
    ...CATEGORIES.map(c => `<button class="chip ${STATE.liveCategory === c.id ? "active" : ""}" data-cat="${c.id}">${c.label}</button>`),
  ].join("");

  const q = STATE.liveQuery.trim().toLowerCase();
  const list = STATE.data.liveItems.filter(it => {
    if (STATE.onlyBreaches && !it.isDirectBreach) return false;
    if (STATE.liveCategory !== "ALL" && it.category !== STATE.liveCategory) return false;
    if (q) {
      const hay = `${it.title} ${it.summary} ${it.sourceName} ${(it.dataClasses || []).join(" ")} ${it.countryOrTag || ""} ${getYear(it.breachDateMillis)}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  const grid = document.getElementById("liveGrid");
  grid.innerHTML = list.length
    ? list.map(renderBreachCard).join("")
    : `<div class="hero-pill-card"><h2>Aucune actualité trouvée</h2><p>Effacez la recherche ou explorez l'onglet Histoire (1971–2026).</p></div>`;
}

function renderHistory() {
  if (!STATE.data) return;
  document.getElementById("eraChips").innerHTML = ERAS.map(e =>
    `<button class="chip amber ${STATE.era === e.id ? "active" : ""}" data-era="${e.id}">${e.label}</button>`
  ).join("");

  const eraObj = ERAS.find(e => e.id === STATE.era) || ERAS[0];
  const q = STATE.historyQuery.trim().toLowerCase();

  let list = STATE.data.archiveItems.filter(it => {
    const y = getYear(it.breachDateMillis);
    if (y < eraObj.min || y > eraObj.max) return false;
    if (q) {
      const hay = `${y} ${it.title} ${it.summary} ${it.sourceName} ${(it.dataClasses || []).join(" ")} ${it.countryOrTag || ""}`.toLowerCase();
      if (!hay.includes(q)) return false;
    }
    return true;
  });

  list = list.slice().sort((a, b) =>
    STATE.oldestFirst ? (a.breachDateMillis - b.breachDateMillis) : (b.breachDateMillis - a.breachDateMillis)
  );

  document.getElementById("historySummary").textContent =
    `${list.length} pages datées (${eraObj.label}) • De 1971 à aujourd'hui.`;

  const shown = list.slice(0, STATE.historyLimit);
  let html = "";
  let prevYear = null;
  let bucket = [];

  const flushBucket = () => {
    if (!bucket.length) return;
    html += `<div class="cards-grid">${bucket.map(renderBreachCard).join("")}</div>`;
    bucket = [];
  };

  for (const it of shown) {
    const y = getYear(it.breachDateMillis);
    if (y !== prevYear) {
      flushBucket();
      html += `<div class="year-divider"><span class="year-divider-pill">📅 ANNÉE ${y}</span><span class="year-divider-line"></span></div>`;
      prevYear = y;
    }
    bucket.push(it);
  }
  flushBucket();

  document.getElementById("historyFeed").innerHTML = html || `<div class="hero-pill-card"><h2>Aucune archive trouvée</h2></div>`;
  const moreBtn = document.getElementById("loadMoreHistoryBtn");
  moreBtn.style.display = list.length > STATE.historyLimit ? "inline-flex" : "none";
  moreBtn.textContent = `Afficher plus (${shown.length} / ${list.length})`;
}

function renderSources() {
  if (!STATE.data) return;
  const all = [...STATE.data.sources, ...(STATE.data.referencePortals || [])];
  const statuses = STATE.data.statuses || {};
  document.getElementById("sourcesList").innerHTML = all.map(src => {
    const st = statuses[src.id];
    const tierCls = src.tier === "A" ? "tag-emerald" : (src.tier === "B" ? "tag-cyan" : "tag-amber");
    const statusPill = src.webOnly
      ? `<span class="pill-tag tag-soft">Portail web</span>`
      : (st && st.ok ? `<span class="pill-tag tag-emerald">✓ ${st.itemCount} infos</span>` : `<span class="pill-tag tag-coral">Hors ligne</span>`);
    return `
      <div class="source-card">
        <h3>${esc(src.name)}</h3>
        <p>${esc(src.description)}</p>
        <div class="pill-row-wrap">
          <span class="pill-tag ${tierCls}">★ Niveau ${esc(src.tier)}</span>
          <span class="pill-tag tag-cyan">${src.language === "FR" ? "FR" : "Traduit FR"}</span>
          ${statusPill}
        </div>
      </div>
    `;
  }).join("");
}

function buildAdvice(item) {
  const txt = `${(item.dataClasses || []).join(" ")} ${item.title} ${item.summary}`.toLowerCase();
  const tips = [];
  if (txt.includes("mot de passe") || txt.includes("password") || txt.includes("identifiant")) {
    tips.push("Changez immédiatement votre mot de passe sur ce service ainsi que sur tout autre site où il était réutilisé, puis activez la double authentification (2FA).");
  }
  if (txt.includes("carte") || txt.includes("iban") || txt.includes("bancaire")) {
    tips.push("Surveillez attentivement vos relevés bancaires et mandats SEPA ; contestez tout prélèvement suspect auprès de votre banque.");
  }
  if (txt.includes("téléphone") || txt.includes("e-mail") || txt.includes("adresse")) {
    tips.push("Méfiez-vous des SMS, e-mails ou appels de « faux conseillers » citant vos vraies coordonnées : ne communiquez jamais de code reçu par SMS.");
  }
  if (txt.includes("santé") || txt.includes("sécurité sociale") || txt.includes("identité") || txt.includes("passeport")) {
    tips.push("Surveillez tout signe d'usurpation d'identité (courriers officiels, ouvertures de comptes) et conservez les preuves en cas de démarche.");
  }
  if (!tips.length) {
    tips.push("Vérifiez si vous possédez un compte chez l'organisation concernée et renouvelez vos identifiants par précaution.");
    tips.push("Restez vigilant face aux campagnes d'hameçonnage (phishing) exploitant cette fuite de données.");
  }
  return tips;
}

function openArticlePage(itemId) {
  if (!STATE.data) return;
  const item = STATE.data.liveItems.find(x => x.id === itemId) || STATE.data.archiveItems.find(x => x.id === itemId);
  if (!item) return;
  STATE.openItem = item;
  STATE.showOriginal = false;
  renderArticlePage();
  const page = document.getElementById("articlePage");
  page.classList.remove("hidden");
  page.setAttribute("aria-hidden", "false");
  page.scrollTop = 0;
  document.body.style.overflow = "hidden";
}

function closeArticlePage() {
  STATE.openItem = null;
  const page = document.getElementById("articlePage");
  page.classList.add("hidden");
  page.setAttribute("aria-hidden", "true");
  document.body.style.overflow = "";
}

function renderArticlePage() {
  const it = STATE.openItem;
  if (!it) return;
  const title = (STATE.showOriginal && it.originalTitle) ? it.originalTitle : it.title;
  const body = (STATE.showOriginal && it.originalSummary) ? it.originalSummary : (it.fullArticle || it.summary);
  const paras = body.split(/\n\n+/).map(p => p.trim()).filter(Boolean);
  const breachDate = fmtFullDate(it.breachDateMillis || it.publishedAtMillis);
  const pubDate = fmtFullDate(it.publishedAtMillis);
  const distinctDates = breachDate !== pubDate;

  document.getElementById("articleContent").innerHTML = `
    ${renderVisual(it, "article-hero")}
    <div class="pill-row-wrap">
      <span class="pill-tag tag-cyan">📅 ${esc(breachDate)}</span>
      ${distinctDates ? `<span class="pill-tag tag-soft">Révélée le ${esc(pubDate)}</span>` : ""}
      ${it.affectedCount ? `<span class="pill-tag tag-coral">👥 ${esc(fmtCount(it.affectedCount))}</span>` : ""}
      <span class="pill-tag ${it.sourceTier === "A" ? "tag-emerald" : (it.sourceTier === "B" ? "tag-cyan" : "tag-amber")}">★ Niveau ${esc(it.sourceTier || "B")}</span>
      ${it.isTranslated && it.originalTitle ? `<button class="pill-tag tag-violet" id="toggleOrigBtn" style="cursor:pointer;">🌐 ${STATE.showOriginal ? "Afficher en FR" : "Traduit FR • Original"}</button>` : ""}
    </div>
    <h1 class="article-h1">${esc(title)}</h1>
    <div class="article-card">
      <h3>📰 Synthèse & détails complets</h3>
      ${paras.map(p => `<p>${esc(p)}</p>`).join("")}
    </div>
    ${(it.dataClasses && it.dataClasses.length) ? `
      <div class="article-card" style="border-color:rgba(255,77,109,0.38);">
        <h3>🔒 Données exposées</h3>
        <div class="pill-row-wrap">${it.dataClasses.map(dc => `<span class="pill-tag tag-coral">${esc(dc)}</span>`).join("")}</div>
      </div>
    ` : ""}
    <div class="article-card">
      <h3>ℹ️ Fiche de l'incident</h3>
      <div class="info-pill-row"><span>Date de l'incident</span><span>${esc(breachDate)}</span></div>
      ${distinctDates ? `<div class="info-pill-row"><span>Date de révélation</span><span>${esc(pubDate)}</span></div>` : ""}
      <div class="info-pill-row"><span>Source citée</span><span>${esc(it.sourceName)}</span></div>
      <div class="info-pill-row"><span>Fiabilité</span><span>Niveau ${esc(it.sourceTier || "B")}</span></div>
      <div class="info-pill-row"><span>Catégorie</span><span>${esc(CAT_LABEL[it.category] || it.category)}</span></div>
      ${it.countryOrTag ? `<div class="info-pill-row"><span>Zone / Domaine</span><span>${esc(it.countryOrTag)}</span></div>` : ""}
      ${it.affectedCount ? `<div class="info-pill-row"><span>Volume estimé</span><span>${esc(fmtCount(it.affectedCount))}</span></div>` : ""}
    </div>
    <div class="article-card" style="border-color:rgba(16,185,129,0.4);">
      <h3>🛡️ Que faire si vous êtes concerné ?</h3>
      ${buildAdvice(it).map(t => `<div class="advice-item">${esc(t)}</div>`).join("")}
    </div>
  `;

  const origBtn = document.getElementById("toggleOrigBtn");
  if (origBtn) {
    origBtn.addEventListener("click", () => {
      STATE.showOriginal = !STATE.showOriginal;
      renderArticlePage();
    });
  }
}

async function loadFeed() {
  const statusEl = document.getElementById("liveStatusLabel");
  statusEl.textContent = "SYNCHRO...";
  try {
    const resp = await fetch(`data/feed.json?t=${Date.now()}`);
    STATE.data = await resp.json();
    const okCount = Object.values(STATE.data.statuses || {}).filter(s => s.ok).length;
    document.getElementById("headerSubtitle").textContent =
      `${okCount}/${STATE.data.sources.length} sources • ${STATE.data.archiveItems.length} fuites (1971–2026)`;
    statusEl.textContent = "EN DIRECT";
    renderLive();
    renderHistory();
    renderSources();
  } catch (_e) {
    statusEl.textContent = "HORS LIGNE";
    document.getElementById("headerSubtitle").textContent = "Connexion requise pour actualiser.";
  }
}

// Navigation & événements
document.getElementById("bottomDock").addEventListener("click", e => {
  const btn = e.target.closest(".dock-item");
  if (!btn) return;
  const tab = btn.dataset.tab;
  STATE.tab = tab;
  document.querySelectorAll(".dock-item").forEach(b => b.classList.toggle("active", b === btn));
  document.querySelectorAll(".tab-panel").forEach(p => p.classList.toggle("active", p.id === `tab-${tab}`));
  window.scrollTo({ top: 0, behavior: "smooth" });
});

document.getElementById("liveChips").addEventListener("click", e => {
  const b = e.target.closest("button");
  if (!b) return;
  if (b.dataset.onlyBreaches) STATE.onlyBreaches = !STATE.onlyBreaches;
  if (b.dataset.cat) STATE.liveCategory = b.dataset.cat;
  renderLive();
});

document.getElementById("eraChips").addEventListener("click", e => {
  const b = e.target.closest("button[data-era]");
  if (!b) return;
  STATE.era = b.dataset.era;
  STATE.historyLimit = 50;
  renderHistory();
});

document.getElementById("liveSearch").addEventListener("input", e => { STATE.liveQuery = e.target.value; renderLive(); });
document.getElementById("historySearch").addEventListener("input", e => { STATE.historyQuery = e.target.value; STATE.historyLimit = 50; renderHistory(); });
document.getElementById("toggleOrderBtn").addEventListener("click", () => {
  STATE.oldestFirst = !STATE.oldestFirst;
  document.getElementById("toggleOrderBtn").textContent = STATE.oldestFirst
    ? "⇅ Depuis le début (1971 → 2026)"
    : "⇅ Plus récentes d'abord (2026 → 1971)";
  renderHistory();
});
document.getElementById("loadMoreHistoryBtn").addEventListener("click", () => { STATE.historyLimit += 50; renderHistory(); });
document.getElementById("refreshBtn").addEventListener("click", () => { loadFeed(); loadLatestGitHubRelease(); });
document.getElementById("brandHome").addEventListener("click", () => { closeArticlePage(); window.scrollTo({ top: 0, behavior: "smooth" }); });

document.getElementById("mainView").addEventListener("click", e => {
  const card = e.target.closest(".breach-card");
  if (card) openArticlePage(card.dataset.id);
});

document.getElementById("articleBackBtn").addEventListener("click", closeArticlePage);
document.getElementById("articleShareBtn").addEventListener("click", async () => {
  if (!STATE.openItem) return;
  const text = `${STATE.openItem.title}\nDate : ${fmtFullDate(STATE.openItem.breachDateMillis)}\nSource : ${STATE.openItem.sourceName}`;
  if (navigator.share) {
    try { await navigator.share({ title: STATE.openItem.title, text }); } catch {}
  } else {
    try { await navigator.clipboard.writeText(text); alert("Résumé copié !"); } catch {}
  }
});
document.addEventListener("keydown", e => { if (e.key === "Escape") closeArticlePage(); });

loadFeed();
loadLatestGitHubRelease();
setInterval(loadFeed, 5 * 60 * 1000);
