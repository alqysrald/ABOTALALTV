const TOKEN_KEY = "abotalal_viewer_token";
const SERIES_SUBCATS = [
  "الكل",
  "المسلسلات اليمنية",
  "المسلسلات العربية",
  "المسلسلات التركية",
  "المسلسلات الهندية",
  "المسلسلات الأجنبية",
  "المسلسلات التاريخية"
];
const MOVIE_SUBCATS = [
  "الكل",
  "الأفلام العربية",
  "الأفلام الهندية",
  "الأفلام التركية",
  "الأفلام الأجنبية",
  "الأفلام التاريخية",
  "الأفلام الوثائقية"
];
const APP_SUBCATS = [
  "الكل",
  "تطبيقات التواصل الاجتماعي",
  "تطبيقات المراسلة",
  "تطبيقات خدمية",
  "تطبيقات الذكاء الاصطناعي",
  "تطبيقات التصميم",
  "تطبيقات التعليم",
  "تطبيقات متنوعه"
];

let state = {
  token: localStorage.getItem(TOKEN_KEY) || "",
  bootstrap: null,
  catalog: null,
  activeCategoryId: null,
  selectedSubCat: "الكل",
  selectedTranslation: "الكل",
  searchQuery: "",
  currentSeries: null,
  currentSeasonId: null,
  seriesDetailTab: "episodes",
  ws: null,
  unreadChat: 0,
  chatOpen: false,
  notifDrawerOpen: false,
  playingContext: null,
  videoFitMode: "contain",
  playerLocked: false,
  heroTimer: null,
  heroIndex: 0,
  activeDownloadXhr: null,
  isLiveStudioPlayerOpen: false
};

async function initLounge() {
  try {
    const res = await fetch(`/api/v1/bootstrap?token=${encodeURIComponent(state.token)}`);
    const data = await res.json();
    state.bootstrap = data;
    state.token = data.viewer.sessionToken;
    localStorage.setItem(TOKEN_KEY, state.token);

    if (data.viewer.isBlocked) {
      showBlocked("تم حظر هذا الجهاز من الوصول إلى الاستراحة.");
      return;
    }

    applyIdentityAndTheme(data.identity, data.occasion, data.iconConfig, data.episodeDisplay);
    refreshViewerBadges(data.viewer);
    if (!data.chatEnabled) document.getElementById("chat-open-btn").classList.add("hidden");

    renderNotificationDrawerList(data.activeNotifications || []);
    (data.activeNotifications || []).slice(0, 3).forEach(showToastNotification);

    await loadCatalog();
    renderHome();
    connectWebSocket();
    loadChatHistory();
    setInterval(sendHeartbeat, 20000);
  } catch (err) {
    console.error("Bootstrap error:", err);
  }
}

async function loadCatalog() {
  const res = await fetch(`/api/v1/catalog?token=${encodeURIComponent(state.token)}`);
  if (res.status === 403) {
    showBlocked("تم حظر وصول هذا الجهاز.");
    return;
  }
  state.catalog = await res.json();
}

function applyIdentityAndTheme(identity, occasion, iconCfg, epDisplay) {
  const id = identity || {};
  document.title = id.loungeName || "ABOTALAL TV";

  const brandNameEl = document.getElementById("brand-name");
  if (brandNameEl && id.loungeName) {
    const parts = id.loungeName.trim().split(" ");
    if (parts.length > 1) {
      const last = parts.pop();
      brandNameEl.innerHTML = `<span>${escapeHtml(parts.join(" "))}</span> <span class="tv-red">${escapeHtml(last)}</span>`;
    } else {
      brandNameEl.innerHTML = `<span>${escapeHtml(id.loungeName)}</span>`;
    }
  }
  const promoBrand = document.getElementById("promo-brand-title");
  if (promoBrand && id.loungeName) promoBrand.textContent = id.loungeName;

  const brandSub = document.getElementById("brand-subtitle");
  if (brandSub) brandSub.textContent = id.subtitle || "استراحة عملاقة .. عالم من الترفيه";
  document.getElementById("footer-about").textContent = id.aboutText || "";
  document.getElementById("footer-contact").textContent = id.contactInfo || "";

  const logoEl = document.getElementById("brand-logo");
  const fallbackGlobal = state.bootstrap?.fallbackImages?.globalFallbackPath;
  logoEl.src = id.logoPath
    ? `/media/asset?path=${encodeURIComponent(id.logoPath)}`
    : (fallbackGlobal ? `/media/asset?path=${encodeURIComponent(fallbackGlobal)}` : "/assets/logo-default.jpg");
  logoEl.onerror = () => { logoEl.onerror = null; logoEl.src = "/assets/logo-default.jpg"; };

  const root = document.documentElement.style;
  if (id.primaryColorHex) root.setProperty("--primary", id.primaryColorHex);
  if (id.secondaryColorHex) root.setProperty("--gold", id.secondaryColorHex);
  if (id.accentRedHex) root.setProperty("--red", id.accentRedHex);
  if (id.backgroundColorHex) root.setProperty("--bg", id.backgroundColorHex);

  if (id.backgroundImagePath) {
    const bgUrl = `/media/asset?path=${encodeURIComponent(id.backgroundImagePath)}`;
    document.body.style.backgroundImage = `linear-gradient(rgba(4,13,36,0.82), rgba(4,13,36,0.88)), url('${bgUrl}')`;
  } else {
    document.body.style.backgroundImage = "";
  }

  if (iconCfg) {
    root.setProperty("--icon-size", `${iconCfg.sizePx || 46}px`);
    root.setProperty("--icon-radius", `${iconCfg.cornerRadiusPx ?? 14}px`);
    root.setProperty("--icon-border-width", `${iconCfg.borderWidthPx ?? 1}px`);
    if (iconCfg.borderColorHex) root.setProperty("--icon-border-color", iconCfg.borderColorHex);
    if (iconCfg.bgColorHex) root.setProperty("--icon-bg", iconCfg.bgColorHex);
  }

  if (epDisplay) {
    root.setProperty("--ep-gap", `${epDisplay.spacingPx || 12}px`);
    root.setProperty("--ep-col-width", `${epDisplay.columnWidthPx || 210}px`);
    root.setProperty("--ep-cols", `${epDisplay.columnsCount || 3}`);
  }

  const ramadanLayer = document.getElementById("ramadan-layer");
  const occBanner = document.getElementById("occasion-banner");
  if (occasion && occasion.enabled) {
    if (occasion.ramadanAtmosphere && occasion.lanternsEnabled) ramadanLayer.classList.remove("hidden");
    else ramadanLayer.classList.add("hidden");
    if (occasion.greetingText) {
      occBanner.textContent = occasion.greetingText;
      occBanner.classList.remove("hidden");
    } else occBanner.classList.add("hidden");
  } else {
    ramadanLayer.classList.add("hidden");
    occBanner.classList.add("hidden");
  }
}

function refreshViewerBadges(viewer) {
  if (!viewer) return;
  document.getElementById("viewer-name-label").textContent = viewer.displayName || "مشاهد";
  const subLabel = document.getElementById("sub-status-label");
  if (subLabel) {
    if (viewer.hasActivePaidSubscription) {
      subLabel.textContent = "VIP مفعّل";
    } else {
      subLabel.textContent = "تفعيل / دخول";
    }
  }
}

function setActiveTopNav(btnId) {
  ["nav-home-btn", "nav-live-btn", "nav-new-eps-btn", "nav-apps-btn", "nav-search-btn", "nav-fav-btn"].forEach(id => {
    const el = document.getElementById(id);
    if (el) el.classList.toggle("active", id === btnId);
  });
}

function showSection(id) {
  ["home-view", "category-view", "search-view", "series-detail-view", "watch-view"].forEach(s => {
    document.getElementById(s).classList.toggle("hidden", s !== id);
  });
  window.scrollTo({ top: 0, behavior: "smooth" });
}

function stopHeroTimer() {
  if (state.heroTimer) {
    clearInterval(state.heroTimer);
    state.heroTimer = null;
  }
}

function navigateHome() {
  state.activeCategoryId = null;
  state.selectedSubCat = "الكل";
  state.selectedTranslation = "الكل";
  state.playingContext = null;
  setActiveTopNav("nav-home-btn");
  showSection("home-view");
  renderHome();
}

function selectCategory(catId) {
  stopHeroTimer();
  state.activeCategoryId = catId;
  state.selectedSubCat = "الكل";
  state.selectedTranslation = "الكل";
  if (catId === null) {
    navigateHome();
  } else {
    const cat = state.catalog?.categories?.find(c => c.id === catId);
    setActiveTopNav(cat?.sectionType === "APPS" ? "nav-apps-btn" : null);
    showSection("category-view");
    renderCategoryPage(catId);
  }
}

function openAppStoreSection() {
  const appCat = (state.catalog?.categories || []).find(c => c.sectionType === "APPS");
  if (appCat) selectCategory(appCat.id);
  else {
    setActiveTopNav("nav-apps-btn");
    showSection("category-view");
    renderAppStorePage(state.catalog?.androidApps || []);
  }
}

function categoryEmoji(cat) {
  const k = (cat.iconKey || "").toLowerCase();
  const t = (cat.sectionType || "").toUpperCase();
  if (k === "crescent") return "🌙";
  if (k === "new_episodes" || t === "EPISODES") return "✨";
  if (k === "sparkles") return "🎌";
  if (k === "sports") return "🥊";
  if (k === "comedy") return "🎭";
  if (k === "quran") return "📖";
  if (k === "library") return "🏛️";
  if (t === "SERIES") return "📺";
  if (t === "MOVIES") return "🎬";
  if (t === "LIVE") return "📡";
  if (t === "AUDIO") return "🎧";
  if (t === "BOOKS") return "📚";
  if (t === "APPS") return "🤖";
  return "🎞️";
}

function renderCategoryIconHtml(cat) {
  const customStyle = [
    cat.iconSizeDp ? `width:${cat.iconSizeDp}px;height:${cat.iconSizeDp}px;` : "",
    cat.iconRadiusDp >= 0 ? `border-radius:${cat.iconRadiusDp}px;` : "",
    cat.iconBorderWidthDp >= 0 ? `border-width:${cat.iconBorderWidthDp}px;` : "",
    cat.iconBorderColorHex ? `border-color:${cat.iconBorderColorHex};` : "",
    cat.iconBgColorHex ? `background:${cat.iconBgColorHex};` : ""
  ].join("");

  if (cat.customIconPath) {
    return `<div class="icon-tile-media" style="${customStyle}"><img src="/media/asset?path=${encodeURIComponent(cat.customIconPath)}" alt="${escapeHtml(cat.title)}" /></div>`;
  }
  return `<div class="icon-tile-media" style="${customStyle}"><span class="icon-tile-emoji">${categoryEmoji(cat)}</span></div>`;
}

function renderIconDock(activeCatId) {
  const cats = state.catalog?.categories || [];
  return `
    <div class="icon-dock">
      ${cats.map(c => `
        <button class="icon-tile ${activeCatId === c.id ? "active" : ""}" onclick="${c.sectionType === "EPISODES" ? "openNewEpisodesPage()" : `selectCategory(${c.id})`}">
          ${renderCategoryIconHtml(c)}
          <div class="icon-tile-label">${escapeHtml(c.title)}</div>
        </button>
      `).join("")}
    </div>
  `;
}

function buildHeroSlides() {
  const cfg = state.bootstrap?.sliderConfig || { mode: "HYBRID", autoSlideSec: 5, maxAutoSlides: 5 };
  const manual = (state.bootstrap?.heroSlides || []).filter(s => s.isActive);
  const identity = state.bootstrap?.identity || {};
  const occasion = state.bootstrap?.occasion || {};
  const cat = state.catalog || {};

  const autoList = [];
  (cat.series || []).slice(0, 3).forEach(s => {
    autoList.push({
      slideType: "CONTENT",
      contentType: "SERIES",
      contentId: s.id,
      title: s.title,
      subtitle: s.description || `${s.subCategory} • ${s.releaseYear}`,
      badgeText: s.isNew ? "مسلسل جديد" : s.subCategory,
      imagePath: s.coverPath || s.posterPath,
      buttonText: "مشاهدة الآن",
      actionUrl: ""
    });
  });
  (cat.movies || []).slice(0, 2).forEach(m => {
    autoList.push({
      slideType: "CONTENT",
      contentType: "MOVIES",
      contentId: m.id,
      title: m.title,
      subtitle: m.description || `${m.subCategory} • ${m.releaseYear}`,
      badgeText: "فيلم",
      imagePath: m.coverPath || m.posterPath,
      buttonText: "مشاهدة الفيلم",
      actionUrl: ""
    });
  });

  let slides = [];
  if (cfg.mode === "MANUAL") {
    slides = manual;
  } else if (cfg.mode === "AUTO_NEW") {
    slides = autoList.slice(0, cfg.maxAutoSlides || 5);
  } else {
    slides = [...manual, ...autoList].slice(0, Math.max(manual.length, cfg.maxAutoSlides || 5));
  }

  if (slides.length === 0) {
    slides.push({
      slideType: "AD",
      contentType: "",
      contentId: 0,
      title: identity.welcomePhrase || "ABOTALAL TV",
      subtitle: identity.aboutText || "استمتع بمشاهدة أحدث المسلسلات والأفلام عبر Wi-Fi",
      badgeText: occasion.enabled && occasion.greetingText ? occasion.greetingText : (identity.loungeName || "ABOTALAL TV"),
      imagePath: identity.heroBannerPath || "",
      buttonText: "🔍 استكشاف المكتبة",
      actionUrl: "#search"
    });
  }
  return slides;
}

function getHeroSlideHtml(slide, idx, total) {
  const occasion = state.bootstrap?.occasion || {};
  const imgUrl = slide.imagePath
    ? `/media/asset?path=${encodeURIComponent(slide.imagePath)}`
    : (occasion.enabled && occasion.ramadanBackdrop ? "/assets/ramadan-default.jpg" : "/assets/hero-default.jpg");
  const topTag = slide.badgeText || (occasion.enabled && occasion.greetingText ? occasion.greetingText : "ABOTALAL TV");

  const dots = Array.from({ length: total }, (_, i) =>
    `<button class="hero-dot ${i === idx ? "active" : ""}" onclick="goHeroSlide(${i})"></button>`
  ).join("");

  return `
    <img src="${imgUrl}" class="hero-bg" alt="${escapeHtml(slide.title)}" />
    <div class="hero-scrim">
      <span class="hero-top-tag">${escapeHtml(topTag)}</span>
      <div>
        <div class="hero-title">${escapeHtml(slide.title)}</div>
        <div class="hero-desc">${escapeHtml(slide.subtitle || "")}</div>
      </div>
      <div class="hero-bottom-row">
        <div style="display:flex;gap:10px;flex-wrap:wrap;">
          <button class="pill-btn red" onclick="activateHeroSlide(${idx})">▶ ${escapeHtml(slide.buttonText || "مشاهدة الآن")}</button>
          ${total > 1 ? `<button class="pill-btn" onclick="goHeroSlide(${(idx - 1 + total) % total})">السابق</button><button class="pill-btn" onclick="goHeroSlide(${(idx + 1) % total})">التالي</button>` : ""}
        </div>
        <div class="hero-dots">${dots}</div>
      </div>
    </div>
  `;
}

function goHeroSlide(idx) {
  const slides = state._heroSlides || [];
  if (!slides.length) return;
  state.heroIndex = ((idx % slides.length) + slides.length) % slides.length;
  const el = document.getElementById("hero-carousel-box");
  if (el) el.innerHTML = getHeroSlideHtml(slides[state.heroIndex], state.heroIndex, slides.length);
}

function activateHeroSlide(idx) {
  const slide = (state._heroSlides || [])[idx];
  if (!slide) return;
  if (slide.slideType === "CONTENT" && slide.contentId > 0) {
    const t = slide.contentType === "MOVIE" ? "MOVIES" : slide.contentType === "PROGRAM" ? "PROGRAMS" : slide.contentType === "APP" ? "APPS" : slide.contentType;
    openContent(t, slide.contentId);
  } else if (slide.actionUrl) {
    if (slide.actionUrl === "#search") openAdvancedSearchPage();
    else if (slide.actionUrl.startsWith("http")) window.open(slide.actionUrl, "_blank", "noopener");
    else openAdvancedSearchPage();
  } else {
    openAdvancedSearchPage();
  }
}

function episodeContainerClass() {
  const epCfg = state.bootstrap?.episodeDisplay || { layoutMode: "HORIZONTAL", cardSize: "MEDIUM" };
  const modeCls = epCfg.layoutMode === "VERTICAL" ? "ep-vertical" : epCfg.layoutMode === "GRID" ? "ep-grid" : "ep-horizontal";
  const szCls = `sz-${epCfg.cardSize || "MEDIUM"}`;
  return `episodes-container ${modeCls} ${szCls}`;
}

function renderHome() {
  stopHeroTimer();
  const home = document.getElementById("home-view");
  const identity = state.bootstrap?.identity || {};
  const sliderCfg = state.bootstrap?.sliderConfig || { autoSlideSec: 5 };
  const cat = state.catalog;
  if (!cat) return;

  const slides = buildHeroSlides();
  state._heroSlides = slides;
  state.heroIndex = state.heroIndex % slides.length;

  const latestSeries = cat.latestSeries || cat.series?.[0] || null;
  let html = `
    <div id="hero-carousel-box" class="hero-carousel">
      ${getHeroSlideHtml(slides[state.heroIndex], state.heroIndex, slides.length)}
    </div>
    ${renderIconDock(null)}
  `;

  if (latestSeries) {
    const lp = latestSeries.posterPath ? `/media/asset?path=${encodeURIComponent(latestSeries.posterPath)}` : "/assets/logo-default.jpg";
    html += `
      <div class="latest-spotlight" onclick="openContent('SERIES', ${latestSeries.id})" style="cursor:pointer;">
        <img src="${lp}" alt="${escapeHtml(latestSeries.title)}" />
        <div>
          <div style="display:flex;gap:6px;flex-wrap:wrap;margin-bottom:6px;">
            <span class="card-tag new">آخر مسلسل تم إضافته</span>
            <span class="card-tag">${escapeHtml(latestSeries.translationType || "أصلي")}</span>
            <span class="card-tag paid">${latestSeries.releaseYear}</span>
          </div>
          <h3 style="margin:0 0 6px;font-size:1.2rem;font-weight:900;">${escapeHtml(latestSeries.title)}</h3>
          <div style="color:var(--muted);font-size:0.86rem;">${escapeHtml(latestSeries.subCategory || "")} • ${latestSeries.seasonsCount} مواسم • ⭐ ${latestSeries.rating || "-"}</div>
        </div>
        <button class="pill-btn red">▶ فتح المسلسل</button>
      </div>
    `;
  }

  const vc = state.bootstrap?.viewerControl || {};
  const vcSections = Array.isArray(vc.sections) ? vc.sections : [];
  const defaultLimit = Math.max(1, Math.min(50, vc.defaultHomeItemsPerSection || 10));
  const findSecCtrl = (slug) => vcSections.find(s => s.slug === slug) || null;

  const recentEps = cat.recentEpisodes || [];
  const epSecCtrl = findSecCtrl("new_episodes");
  const epLimit = epSecCtrl ? Math.max(1, Math.min(50, epSecCtrl.homeItemLimit || defaultLimit)) : defaultLimit;
  if (cat.newEpisodesEnabled && recentEps.length > 0 && (!epSecCtrl || epSecCtrl.isVisibleOnHome !== false)) {
    html += `
      <div class="section-block">
        <div class="section-head">
          <h2>✨ ${escapeHtml((epSecCtrl && epSecCtrl.customTitle) || "الحلقات الجديدة المضافة")}</h2>
          <button class="pill-btn accent" onclick="openNewEpisodesPage()">المزيد (${recentEps.length}) ⬅</button>
        </div>
        <div class="${episodeContainerClass()}">
          ${recentEps.slice(0, epLimit).map(dto => renderRecentEpisodeCard(dto)).join("")}
        </div>
      </div>
    `;
  }

  // Order Categories per viewerControl or identity.homeFeaturedMode
  const feat = identity.homeFeaturedMode || "ALL_RECENT";
  const orderedCats = [...(cat.categories || [])].sort((a, b) => {
    const ca = findSecCtrl(a.slug);
    const cb = findSecCtrl(b.slug);
    if (ca || cb) {
      return (ca ? ca.sortOrder : (a.sortOrder || 0)) - (cb ? cb.sortOrder : (b.sortOrder || 0));
    }
    const score = (c) => {
      if (feat === "SERIES_FIRST" && c.sectionType === "SERIES") return -100;
      if (feat === "MOVIES_FIRST" && c.sectionType === "MOVIES") return -100;
      if (feat === "LIVE_FIRST" && c.sectionType === "LIVE") return -100;
      return c.sortOrder || 0;
    };
    return score(a) - score(b);
  });

  for (const c of orderedCats) {
    if (c.sectionType === "EPISODES") continue;
    const sc = findSecCtrl(c.slug);
    if (sc && sc.isVisibleOnHome === false) continue;
    const limit = sc ? Math.max(1, Math.min(50, sc.homeItemLimit || defaultLimit)) : defaultLimit;
    const titleText = (sc && sc.customTitle) || c.title;
    const items = getItemsForCategory(c);
    if (items.length === 0) continue;

    if (c.sectionType === "APPS") {
      html += `
        <div class="section-block">
          <div class="section-head">
            <h2>📱 ${escapeHtml(titleText)}</h2>
            <button class="pill-btn gold" onclick="selectCategory(${c.id})">دخول المتجر (${items.length})</button>
          </div>
          <div class="store-grid">
            ${items.slice(0, limit).map(renderAppStoreCard).join("")}
          </div>
        </div>
      `;
    } else {
      const containerClass = (sc && sc.layoutStyle === "HORIZONTAL") || c.displayStyle === "CAROUSEL" ? "media-row" : "media-grid";
      html += `
        <div class="section-block">
          <div class="section-head">
            <h2>${categoryEmoji(c)} ${escapeHtml(titleText)}</h2>
            <button class="pill-btn" onclick="selectCategory(${c.id})">عرض الكل (${items.length})</button>
          </div>
          <div class="${containerClass}">
            ${items.slice(0, limit).map(it => renderContentCard(c.sectionType, it, c.displayStyle === "WIDE")).join("")}
          </div>
        </div>
      `;
    }
  }

  if (cat.categories.every(c => getItemsForCategory(c).length === 0) && recentEps.length === 0) {
    html += `<div class="empty-state">لم يتم إضافة محتوى بعد من لوحة الإدارة. أضف المسلسلات أو الأفلام أو القنوات لتظهر هنا فوراً.</div>`;
  }

  home.innerHTML = html;

  if (slides.length > 1) {
    const sec = Math.max(2, sliderCfg.autoSlideSec || 5) * 1000;
    state.heroTimer = setInterval(() => goHeroSlide(state.heroIndex + 1), sec);
  }
}

function renderRecentEpisodeCard(dto) {
  const ep = dto.episode;
  const poster = ep.thumbnailPath || dto.seriesPosterPath || "";
  const fbUrl = getFallbackImageUrl("EPISODES");
  const imgSrc = poster ? `/media/asset?path=${encodeURIComponent(poster)}` : fbUrl;
  const dlInfo = getDownloadButtonMeta(ep, Boolean(ep.videoPath));
  return `
    <div class="media-card wide ep-card" onclick="openRecentEpisode(${ep.id}, ${ep.seriesId})">
      <div class="card-poster-wrap">
        <img src="${imgSrc}" class="card-poster" loading="lazy" alt="${escapeHtml(dto.seriesTitle)}" onerror="this.onerror=null;this.src='${fbUrl}'" />
        <div class="card-badges-top">
          <span class="card-tag new">جديد</span>
          <span class="card-tag">${escapeHtml(ep.sourceType || "LOCAL")}</span>
        </div>
      </div>
      <div class="card-body">
        <div class="card-title">${escapeHtml(dto.seriesTitle)} — ح${ep.episodeNumber}</div>
        <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-top:4px;">
          <div class="card-meta" style="margin-top:0;">${escapeHtml(ep.title)} • ${escapeHtml(dto.translationType || "")}</div>
          ${dlInfo.visible ? `<button class="dl-btn ${dlInfo.isPaid ? "paid" : ""}" onclick="event.stopPropagation(); openFastDownloadModal('EPISODE', ${ep.id}, '${escapeAttr(dto.seriesTitle + " - ح" + ep.episodeNumber)}', '${escapeAttr(ep.videoPath || "")}', 0)">⬇</button>` : ""}
        </div>
      </div>
    </div>
  `;
}

function renderAppStoreCard(app) {
  const fbUrl = getFallbackImageUrl("APPS");
  const iconSrc = app.iconPath ? `/media/asset?path=${encodeURIComponent(app.iconPath)}` : fbUrl;
  return `
    <div class="store-card" onclick="openAppDownloadById(${app.id})">
      <img src="${iconSrc}" class="store-icon" loading="lazy" alt="${escapeHtml(app.name)}" onerror="this.onerror=null;this.src='${fbUrl}'" />
      <div class="store-info">
        <div class="store-title-row">
          <span class="store-name">${escapeHtml(app.name)}</span>
          ${app.hasUpdate ? `<span class="card-tag new">تحديث جديد</span>` : ""}
          ${app.accessType === "PAID" ? `<span class="card-tag paid">مدفوع</span>` : `<span class="card-tag free">مجاني</span>`}
        </div>
        <div class="store-dev">${escapeHtml(app.subCategory || "تطبيقات")} ${app.developer ? `• ${escapeHtml(app.developer)}` : ""}</div>
        <div class="store-meta-row">
          <span>📦 ${formatBytes(app.fileSizeBytes)}</span>
          <span>v${escapeHtml(app.versionName || "1.0")}</span>
          <span>⬇ ${app.downloadCount || 0}</span>
        </div>
      </div>
      <button class="pill-btn gold" onclick="event.stopPropagation(); openAppDownloadById(${app.id})">فتح</button>
    </div>
  `;
}

function renderAppStorePage(appsList, catObj = null) {
  const view = document.getElementById("category-view");
  const filtered = state.selectedSubCat === "الكل"
    ? appsList
    : appsList.filter(a => (a.subCategory || "تطبيقات متنوعه") === state.selectedSubCat);

  view.innerHTML = `
    ${renderIconDock(catObj?.id || null)}
    <div class="section-head">
      <h2>📱 ${escapeHtml(catObj?.title || "متجر تطبيقات Android")} (${filtered.length})</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ العودة للرئيسية</button>
    </div>
    <div class="subcat-bar">
      ${APP_SUBCATS.map(sc => `<button class="cat-chip ${state.selectedSubCat === sc ? "active" : ""}" onclick="setAppSubFilter('${sc}', ${catObj?.id || 0})">${sc}</button>`).join("")}
    </div>
    ${filtered.length ? `<div class="store-grid">${filtered.map(renderAppStoreCard).join("")}</div>` : `<div class="empty-state">لا توجد تطبيقات في هذا القسم حالياً.</div>`}
  `;
}

function setAppSubFilter(sc, catId) {
  state.selectedSubCat = sc;
  if (catId > 0) renderCategoryPage(catId);
  else renderAppStorePage(state.catalog?.androidApps || []);
}

function renderCategoryPage(catId) {
  const cat = state.catalog?.categories.find(c => c.id === catId);
  const view = document.getElementById("category-view");
  if (!cat) return;

  if (cat.sectionType === "APPS") {
    renderAppStorePage(getItemsForCategory(cat), cat);
    return;
  }

  let items = getItemsForCategory(cat);
  if (cat.sectionType === "SERIES" && state.selectedSubCat !== "الكل") {
    items = items.filter(s => matchSubCat(s.subCategory, state.selectedSubCat));
  }
  if (cat.sectionType === "MOVIES" && state.selectedSubCat !== "الكل") {
    items = items.filter(m => matchSubCat(m.subCategory, state.selectedSubCat));
  }
  if ((cat.sectionType === "SERIES" || cat.sectionType === "MOVIES") && state.selectedTranslation !== "الكل") {
    items = items.filter(it => it.translationType === state.selectedTranslation);
  }

  let subBar = "";
  if (cat.sectionType === "SERIES") {
    subBar = `
      <div class="subcat-bar">
        ${SERIES_SUBCATS.map(sc => `<button class="cat-chip ${state.selectedSubCat === sc ? "active" : ""}" onclick="setCatSubFilter(${catId}, '${sc}')">${sc}</button>`).join("")}
      </div>
    `;
  } else if (cat.sectionType === "MOVIES") {
    subBar = `
      <div class="subcat-bar">
        ${MOVIE_SUBCATS.map(sc => `<button class="cat-chip ${state.selectedSubCat === sc ? "active" : ""}" onclick="setCatSubFilter(${catId}, '${sc}')">${sc}</button>`).join("")}
      </div>
    `;
  }

  const transBar = (cat.sectionType === "SERIES" || cat.sectionType === "MOVIES") ? `
    <div class="subcat-bar">
      ${["الكل", "مترجم", "مدبلج", "أصلي"].map(t => `<button class="cat-chip ${state.selectedTranslation === t ? "active" : ""}" onclick="setCatTranslation(${catId}, '${t}')">${t}</button>`).join("")}
    </div>
  ` : "";

  view.innerHTML = `
    ${renderIconDock(catId)}
    <div class="section-head">
      <h2>${categoryEmoji(cat)} ${escapeHtml(cat.title)}</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ العودة للرئيسية</button>
    </div>
    ${subBar}
    ${transBar}
    ${items.length ? `<div class="media-grid">${items.map(it => renderContentCard(cat.sectionType, it, cat.displayStyle === "WIDE")).join("")}</div>` : `<div class="empty-state">لا يوجد محتوى مطابق في هذا القسم حالياً.</div>`}
  `;
}

function setCatSubFilter(catId, sc) {
  state.selectedSubCat = sc;
  renderCategoryPage(catId);
}

function setCatTranslation(catId, t) {
  state.selectedTranslation = t;
  renderCategoryPage(catId);
}

function matchSubCat(stored, target) {
  if (!stored) return false;
  return stored === target || target.endsWith(stored) || stored.endsWith(target);
}

function openNewEpisodesPage() {
  stopHeroTimer();
  setActiveTopNav("nav-new-eps-btn");
  showSection("category-view");
  const view = document.getElementById("category-view");
  const eps = state.catalog?.recentEpisodes || [];
  view.innerHTML = `
    <div class="section-head">
      <h2>✨ الحلقات الجديدة المضافة (${eps.length})</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ العودة للرئيسية</button>
    </div>
    ${eps.length ? `<div class="${episodeContainerClass()}">${eps.map(renderRecentEpisodeCard).join("")}</div>` : `<div class="empty-state">لا توجد حلقات مضافة حديثاً.</div>`}
  `;
}

function openLiveDirectory() {
  stopHeroTimer();
  setActiveTopNav("nav-live-btn");
  showSection("category-view");
  const view = document.getElementById("category-view");
  const channels = state.catalog?.liveChannels || [];
  view.innerHTML = `
    <div class="section-head">
      <h2>📡 البث التلفزيوني المباشر (${channels.length})</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ العودة للرئيسية</button>
    </div>
    ${channels.length ? `<div class="media-grid">${channels.map(ch => renderContentCard("LIVE", ch, true)).join("")}</div>` : `<div class="empty-state">لا توجد قنوات بث مباشر مفعلة حالياً.</div>`}
  `;
}

function openFavoritesPage() {
  stopHeroTimer();
  setActiveTopNav("nav-fav-btn");
  showSection("category-view");
  const view = document.getElementById("category-view");
  const favs = state.catalog?.favorites || [];
  const cards = favs.map(f => {
    if (f.contentType === "SERIES") {
      const s = state.catalog.series.find(x => x.id === f.contentId);
      return s ? renderContentCard("SERIES", s) : "";
    }
    if (f.contentType === "MOVIE") {
      const m = state.catalog.movies.find(x => x.id === f.contentId);
      return m ? renderContentCard("MOVIES", m) : "";
    }
    return "";
  }).filter(Boolean);

  view.innerHTML = `
    <div class="section-head">
      <h2>⭐ المفضلة (${cards.length})</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ العودة للرئيسية</button>
    </div>
    ${cards.length ? `<div class="media-grid">${cards.join("")}</div>` : `<div class="empty-state">لم تقم بإضافة أعمال إلى المفضلة بعد.</div>`}
  `;
}

function openAdvancedSearchPage(initialQuery = "") {
  stopHeroTimer();
  setActiveTopNav("nav-search-btn");
  showSection("search-view");
  const view = document.getElementById("search-view");
  const allSubs = ["", ...SERIES_SUBCATS.slice(1), ...MOVIE_SUBCATS.slice(1), ...APP_SUBCATS.slice(1)];

  view.innerHTML = `
    <div class="section-head">
      <h2>🔍 شريط البحث المتقدم</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ العودة للرئيسية</button>
    </div>
    <div class="adv-search-panel">
      <input id="adv-q" type="search" value="${escapeHtml(initialQuery)}" placeholder="ابحث بالاسم، الوصف، المؤلف..." oninput="runAdvancedSearch()" />
      <select id="adv-section" onchange="runAdvancedSearch()">
        <option value="">جميع الأقسام</option>
        <option value="SERIES">المسلسلات</option>
        <option value="EPISODES">الحلقات</option>
        <option value="MOVIES">الأفلام</option>
        <option value="LIVE">البث المباشر</option>
        <option value="PROGRAMS">البرامج</option>
        <option value="AUDIO">الصوتيات والقرآن</option>
        <option value="BOOKS">الكتب</option>
        <option value="APPS">تطبيقات Android</option>
      </select>
      <select id="adv-subcat" onchange="runAdvancedSearch()">
        <option value="">كل التصنيفات الفرعية</option>
        ${allSubs.filter(Boolean).map(s => `<option value="${s}">${s}</option>`).join("")}
      </select>
      <select id="adv-trans" onchange="runAdvancedSearch()">
        <option value="">كل حالات الترجمة</option>
        <option value="مترجم">مترجم</option>
        <option value="مدبلج">مدبلج</option>
        <option value="أصلي">أصلي</option>
      </select>
      <input id="adv-year" type="number" placeholder="السنة (مثال: 2026)" oninput="runAdvancedSearch()" />
      <select id="adv-new" onchange="runAdvancedSearch()">
        <option value="">الكل (جديد + أرشيف)</option>
        <option value="true">المحتوى الجديد فقط</option>
      </select>
    </div>
    <div id="adv-results"></div>
  `;
  runAdvancedSearch();
}

async function runAdvancedSearch() {
  const q = document.getElementById("adv-q")?.value || "";
  const sectionType = document.getElementById("adv-section")?.value || "";
  const subCategory = document.getElementById("adv-subcat")?.value || "";
  const translationType = document.getElementById("adv-trans")?.value || "";
  const year = document.getElementById("adv-year")?.value || "";
  const isNew = document.getElementById("adv-new")?.value || "";

  const params = new URLSearchParams();
  if (q) params.set("q", q);
  if (sectionType) params.set("sectionType", sectionType);
  if (subCategory) params.set("subCategory", subCategory);
  if (translationType) params.set("translationType", translationType);
  if (year) params.set("year", year);
  if (isNew) params.set("isNew", isNew);

  const res = await fetch(`/api/v1/search?${params.toString()}`);
  const data = await res.json();
  const cards = [
    ...(data.series || []).map(x => renderContentCard("SERIES", x)),
    ...(data.episodes || []).map(dto => renderRecentEpisodeCard(dto)),
    ...(data.movies || []).map(x => renderContentCard("MOVIES", x)),
    ...(data.liveChannels || []).map(x => renderContentCard("LIVE", x, true)),
    ...(data.programs || []).map(x => renderContentCard("PROGRAMS", x, true)),
    ...(data.audioFiles || []).map(x => renderContentCard("AUDIO", x)),
    ...(data.books || []).map(x => renderContentCard("BOOKS", x)),
    ...(data.androidApps || []).map(x => renderAppStoreCard(x))
  ];
  document.getElementById("adv-results").innerHTML = cards.length
    ? `<div class="media-grid">${cards.join("")}</div>`
    : `<div class="empty-state">لا توجد نتائج مطابقة لمعايير البحث الحالية.</div>`;
}

function handleQuickSearch(q) {
  state.searchQuery = q;
  if (q.trim().length > 0) openAdvancedSearchPage(q);
}

function getItemsForCategory(cat) {
  const c = state.catalog;
  if (!c) return [];
  switch (cat.sectionType) {
    case "SERIES": return c.series.filter(x => x.categoryId === cat.id);
    case "MOVIES": return c.movies.filter(x => x.categoryId === cat.id);
    case "PROGRAMS": return c.programs.filter(x => x.categoryId === cat.id);
    case "LIVE": return c.liveChannels.filter(x => x.categoryId === cat.id);
    case "AUDIO": return c.audioFiles.filter(x => x.categoryId === cat.id);
    case "BOOKS": return c.books.filter(x => x.categoryId === cat.id);
    case "APPS": return c.androidApps.filter(x => x.categoryId === cat.id);
    default: return [];
  }
}

function renderContentCard(sectionType, item, forceWide = false) {
  if (sectionType === "APPS") return renderAppStoreCard(item);
  const title = item.title || item.name || "";
  const poster = item.posterPath || item.logoPath || item.coverPath || item.iconPath || "";
  const fbUrl = getFallbackImageUrl(sectionType);
  const imgSrc = poster ? `/media/asset?path=${encodeURIComponent(poster)}` : fbUrl;
  const isPaid = item.accessType === "PAID";
  const cardStyle = state.bootstrap?.identity?.cardStyle || "CINEMA";
  const wideClass = (forceWide || sectionType === "LIVE" || sectionType === "PROGRAMS") ? "wide" : "";

  const topBadges = [];
  if (item.isNew) topBadges.push(`<span class="card-tag new">جديد</span>`);
  if (item.translationType) topBadges.push(`<span class="card-tag">${escapeHtml(item.translationType)}</span>`);
  topBadges.push(isPaid ? `<span class="card-tag paid">مدفوع</span>` : `<span class="card-tag free">مجاني</span>`);

  const subParts = [item.releaseYear, item.subCategory, item.genre, item.author, item.artistOrReciter, item.versionName].filter(Boolean);
  const sub = subParts.slice(0, 2).join(" • ");

  return `
    <div class="media-card style-${cardStyle} ${wideClass}" onclick="openContent('${sectionType}', ${item.id})">
      <div class="card-poster-wrap">
        <img src="${imgSrc}" class="card-poster" loading="lazy" alt="${escapeHtml(title)}" onerror="this.onerror=null;this.src='${fbUrl}'" />
        <div class="card-badges-top">${topBadges.join("")}</div>
      </div>
      <div class="card-body">
        <div class="card-title">${escapeHtml(title)}</div>
        <div class="card-meta">${escapeHtml(String(sub))}</div>
      </div>
    </div>
  `;
}

async function openRecentEpisode(epId, seriesId) {
  const res = await fetch(`/api/v1/series/${seriesId}`);
  if (!res.ok) return;
  const data = await res.json();
  state.currentSeries = data;
  state.currentSeasonId = data.seasons[0]?.id || null;
  playEpisode(epId);
}

async function openContent(sectionType, id) {
  stopHeroTimer();
  if (sectionType === "SERIES") {
    const res = await fetch(`/api/v1/series/${id}`);
    if (!res.ok) return;
    const data = await res.json();
    state.currentSeries = data;
    state.currentSeasonId = data.seasons[0]?.id || null;
    state.seriesDetailTab = "episodes";
    setActiveTopNav(null);
    showSection("series-detail-view");
    renderSeriesDetails();
    return;
  }

  if (sectionType === "MOVIES" || sectionType === "MOVIE") {
    const m = state.catalog.movies.find(x => x.id === id);
    if (m) openVideoPlayer("MOVIE", m.id, m.title, m.description, m.subtitlePath, [], m.sourceType, m.videoUrl);
  } else if (sectionType === "PROGRAMS" || sectionType === "PROGRAM") {
    const p = state.catalog.programs.find(x => x.id === id);
    if (p) openVideoPlayer("PROGRAM", p.id, p.title, p.description, "", [], p.sourceType, p.videoUrl);
  } else if (sectionType === "LIVE") {
    const ch = state.catalog.liveChannels.find(x => x.id === id);
    if (ch) openLivePlayer(ch);
  } else if (sectionType === "AUDIO") {
    const a = state.catalog.audioFiles.find(x => x.id === id);
    if (a) openAudioPlayer(a);
  } else if (sectionType === "BOOKS" || sectionType === "BOOK") {
    const b = state.catalog.books.find(x => x.id === id);
    if (b) openBookViewer(b);
  } else if (sectionType === "APPS" || sectionType === "APP") {
    openAppDownloadById(id);
  }
}

function renderSeriesDetails() {
  const { series, seasons, episodes } = state.currentSeries;
  const view = document.getElementById("series-detail-view");
  const cover = series.coverPath || series.posterPath;
  const seriesFb = getFallbackImageUrl("SERIES");
  const epFb = getFallbackImageUrl("EPISODES");
  const coverUrl = cover ? `/media/asset?path=${encodeURIComponent(cover)}` : seriesFb;
  const posterUrl = series.posterPath ? `/media/asset?path=${encodeURIComponent(series.posterPath)}` : seriesFb;
  const seasonEps = episodes.filter(e => !state.currentSeasonId || e.seasonId === state.currentSeasonId);
  const similar = (state.catalog?.series || []).filter(s => s.id !== series.id && (s.subCategory === series.subCategory || s.categoryId === series.categoryId)).slice(0, 8);
  const firstEp = seasonEps[0] || episodes[0];

  let tabBody = "";
  if (state.seriesDetailTab === "episodes") {
    tabBody = `
      <div class="subcat-bar">
        ${seasons.map(s => `<button class="cat-chip ${s.id === state.currentSeasonId ? "active" : ""}" onclick="selectSeason(${s.id})">${escapeHtml(s.title)}</button>`).join("")}
      </div>
      <div class="episodes-strip-box">
        <div class="section-head">
          <h2 style="background:none;border:none;padding:0;">🎬 الحلقات المتاحة (${seasonEps.length})</h2>
        </div>
        ${seasonEps.length ? `
          <div class="${episodeContainerClass()}">
            ${seasonEps.map(ep => {
              const epImg = ep.thumbnailPath ? `/media/asset?path=${encodeURIComponent(ep.thumbnailPath)}` : posterUrl;
              const dlInfo = getDownloadButtonMeta(ep, Boolean(ep.videoPath));
              return `
                <div class="media-card wide ep-card" onclick="playEpisode(${ep.id})">
                  <div class="card-poster-wrap">
                    <img src="${epImg}" class="card-poster" alt="${escapeHtml(ep.title)}" onerror="this.onerror=null;this.src='${epFb}'" />
                    <div class="card-badges-top">
                      <span class="card-tag new">▶ الحلقة ${ep.episodeNumber}</span>
                      <span class="card-tag">${escapeHtml(ep.qualityLabel)}</span>
                    </div>
                  </div>
                  <div class="card-body">
                    <div class="card-title">الحلقة ${ep.episodeNumber}: ${escapeHtml(ep.title)}</div>
                    <div style="display:flex;justify-content:space-between;align-items:center;gap:6px;margin-top:4px;">
                      <div class="card-meta" style="margin-top:0;">${escapeHtml(ep.sourceType || "LOCAL")} ${ep.accessType === "PAID" ? "• مدفوع" : ""}</div>
                      ${dlInfo.visible ? `<button class="dl-btn ${dlInfo.isPaid ? "paid" : ""}" onclick="event.stopPropagation(); openFastDownloadModal('EPISODE', ${ep.id}, '${escapeAttr(series.title + " - الحلقة " + ep.episodeNumber)}', '${escapeAttr(ep.videoPath || "")}', 0)">⬇ ${dlInfo.isPaid ? "VIP" : "تحميل"}</button>` : ""}
                    </div>
                  </div>
                </div>
              `;
            }).join("")}
          </div>
        ` : `<div class="empty-state">لا توجد حلقات في هذا الموسم حالياً.</div>`}
      </div>
    `;
  } else if (state.seriesDetailTab === "details") {
    tabBody = `
      <div class="episodes-strip-box">
        <h3>تفاصيل المسلسل</h3>
        <p style="line-height:1.8;color:var(--muted);">${escapeHtml(series.description || "لا يوجد وصف إضافي.")}</p>
        <div>المخرج: ${escapeHtml(series.director || "-")} | الممثلون: ${escapeHtml(series.castMembers || "-")}</div>
      </div>
    `;
  } else if (state.seriesDetailTab === "gallery") {
    let extras = [];
    try { extras = JSON.parse(series.extraImagesJson || "[]"); } catch (e) {}
    tabBody = `
      <div class="episodes-strip-box">
        <h3>صور وفيديوهات (${extras.length})</h3>
        ${extras.length ? `<div class="media-row">${extras.map(p => `<img src="/media/asset?path=${encodeURIComponent(p)}" style="height:150px;border-radius:12px;" />`).join("")}</div>` : `<p style="color:var(--muted);">لا توجد صور إضافية.</p>`}
      </div>
    `;
  } else {
    tabBody = `
      <div class="episodes-strip-box">
        <h3>معلومات إضافية</h3>
        <p>الحالة: ${escapeHtml(series.status)} | القسم: ${escapeHtml(series.subCategory || "-")} | مدة الحلقة: ${series.episodeDurationMin || 45} دقيقة | تاريخ العرض الأول: ${escapeHtml(series.firstAirDate || "-")}</p>
      </div>
    `;
  }

  view.innerHTML = `
    <div class="section-head">
      <h2>📺 ${escapeHtml(series.title)}</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ رجوع للرئيسية</button>
    </div>
    <div class="series-banner-hero">
      <img src="${coverUrl}" alt="${escapeHtml(series.title)}" />
      <div class="series-banner-overlay">
        <div class="hero-dots"><span class="hero-dot active"></span><span class="hero-dot"></span><span class="hero-dot"></span></div>
        ${firstEp ? `<button class="pill-btn red" onclick="playEpisode(${firstEp.id})">▶ مشاهدة الآن</button>` : ""}
      </div>
    </div>
    <div class="detail-royal-card">
      <img src="${posterUrl}" class="detail-poster" alt="${escapeHtml(series.title)}" />
      <div>
        <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;">
          <h1 style="margin:0;font-size:1.75rem;font-weight:900;">${escapeHtml(series.title)}</h1>
          <div style="font-size:1.1rem;font-weight:900;color:var(--gold);">⭐ ${series.rating || "9.0"} / 10</div>
        </div>
        <div style="display:flex;gap:6px;flex-wrap:wrap;margin:8px 0;">
          <span class="card-tag">${escapeHtml(series.translationType || "أصلي")}</span>
          ${series.isNew ? `<span class="card-tag new">جديد</span>` : ""}
          <span class="card-tag free">${escapeHtml(series.subCategory || "مسلسلات")}</span>
        </div>
        <p style="line-height:1.75;color:#e2e8f0;margin:8px 0;">${escapeHtml(series.description || "")}</p>
        <div class="meta-strip">
          <div><div class="m-val">${series.seasonsCount}</div><div class="m-lbl">المواسم</div></div>
          <div><div class="m-val">${escapeHtml((series.genre || "دراما").split("•")[0])}</div><div class="m-lbl">النوع</div></div>
          <div><div class="m-val">${escapeHtml(series.country || "-")}</div><div class="m-lbl">الدولة</div></div>
          <div><div class="m-val">${escapeHtml(series.language || "العربية")}</div><div class="m-lbl">اللغة</div></div>
          <div><div class="m-val">${series.releaseYear}</div><div class="m-lbl">العام</div></div>
        </div>
        <div style="font-size:0.86rem;color:var(--muted);margin-bottom:12px;">
          المؤلفون: ${escapeHtml(series.authors || "-")} &nbsp;|&nbsp; الأجزاء: ${series.seasonsCount}
        </div>
        <div style="display:flex;gap:10px;flex-wrap:wrap;">
          ${firstEp ? `<button class="pill-btn red" onclick="playEpisode(${firstEp.id})">▶ مشاهدة الآن</button>` : ""}
          <button class="pill-btn accent" onclick="toggleFavorite('SERIES', ${series.id})">🔖 إضافة إلى المفضلة</button>
        </div>
      </div>
    </div>
    <div class="detail-tabs">
      <button class="cat-chip ${state.seriesDetailTab === "episodes" ? "active" : ""}" onclick="setSeriesTab('episodes')">▶ الحلقات</button>
      <button class="cat-chip ${state.seriesDetailTab === "details" ? "active" : ""}" onclick="setSeriesTab('details')">ℹ️ تفاصيل المسلسل</button>
      <button class="cat-chip ${state.seriesDetailTab === "gallery" ? "active" : ""}" onclick="setSeriesTab('gallery')">🖼️ صور وفيديوهات</button>
      <button class="cat-chip ${state.seriesDetailTab === "extra" ? "active" : ""}" onclick="setSeriesTab('extra')">📋 معلومات إضافية</button>
    </div>
    ${tabBody}
    ${similar.length ? `
      <div class="episodes-strip-box">
        <div class="section-head"><h2 style="background:none;border:none;padding:0;">⭐ مسلسلات مشابهة</h2></div>
        <div class="media-row">${similar.map(s => renderContentCard("SERIES", s)).join("")}</div>
      </div>
    ` : ""}
  `;
}

function setSeriesTab(tab) { state.seriesDetailTab = tab; renderSeriesDetails(); }
function selectSeason(seasonId) { state.currentSeasonId = seasonId; renderSeriesDetails(); }

function playEpisode(episodeId) {
  const eps = state.currentSeries?.episodes || [];
  const ep = eps.find(e => e.id === episodeId);
  if (!ep) return;
  openVideoPlayer("EPISODE", ep.id, `${state.currentSeries.series.title} — الحلقة ${ep.episodeNumber}`, ep.description, ep.subtitlePath, eps, ep.sourceType, ep.videoUrl);
}

function extractYoutubeId(url) {
  if (!url) return null;
  const patterns = [
    /(?:youtu\.be\/|youtube\.com\/embed\/|youtube-nocookie\.com\/embed\/|youtube\.com\/shorts\/|youtube\.com\/live\/)([A-Za-z0-9_-]{11})/,
    /[?&]v=([A-Za-z0-9_-]{11})/
  ];
  for (const p of patterns) {
    const m = url.match(p);
    if (m) return m[1];
  }
  return null;
}

async function checkStreamPermission(type, id) {
  try {
    const res = await fetch(`/api/v1/stream/check/${type}/${id}?token=${encodeURIComponent(state.token)}`);
    if (!res.ok) return { allowed: true };
    const chk = await res.json();
    if (!chk.allowed) {
      openAccountModal(chk.requiresCode ? "code" : "login", chk.reason || "هذا المحتوى يتطلب تفعيل اشتراك أو تسجيل دخول");
      return chk;
    }
    return chk;
  } catch (e) {
    return { allowed: true };
  }
}

/* Pro Video Player Matching Android Player + Auto-Orientation Detection */
async function openVideoPlayer(type, id, title, desc, subtitlePath, episodeList, sourceType = "LOCAL", externalUrl = "") {
  const perm = await checkStreamPermission(type, id);
  if (!perm.allowed) return;

  showSection("watch-view");
  const view = document.getElementById("watch-view");
  const ytId = (sourceType === "YOUTUBE" || extractYoutubeId(externalUrl)) ? extractYoutubeId(externalUrl) : null;
  const streamUrl = `/media/stream/${type}/${id}?token=${encodeURIComponent(state.token)}`;
  const subTrack = subtitlePath ? `<track id="lounge-sub-track" label="الترجمة العربية" kind="subtitles" srclang="ar" src="/media/asset?path=${encodeURIComponent(subtitlePath)}&vtt=1" default />` : "";

  let nextBtn = "";
  if (type === "EPISODE" && episodeList.length > 0) {
    const idx = episodeList.findIndex(e => e.id === id);
    if (idx >= 0 && idx + 1 < episodeList.length) {
      nextBtn = `<button class="pill-btn gold" onclick="playEpisode(${episodeList[idx + 1].id})">الحلقة التالية ⏭</button>`;
    }
  }

  state.playingContext = { contentType: type, contentId: id, contentTitle: title };
  state.playerLocked = false;
  state.isLiveStudioPlayerOpen = false;

  const dlSourceItem = findMediaItemByTypeAndId(type, id);
  const dlLocalPath = dlSourceItem?.videoPath || dlSourceItem?.audioPath || "";
  const dlInfo = getDownloadButtonMeta(dlSourceItem, Boolean(dlLocalPath) && !ytId);
  const ytWatchUrl = ytId ? `https://www.youtube.com/watch?v=${ytId}` : externalUrl;

  const playerInner = ytId
    ? buildYoutubeIframeHtml(ytId, title)
    : `<video id="lounge-video" autoplay playsinline src="${streamUrl}">${subTrack}</video>`;

  view.innerHTML = `
    <div class="section-head">
      <h2>🎬 ${escapeHtml(title)}</h2>
      <button class="pill-btn red" onclick="${type === "EPISODE" ? "showSection('series-detail-view')" : "navigateHome()"}">⬅ رجوع</button>
    </div>

    <div class="player-shell landscape-video" id="player-shell-box">
      <div class="player-top-badges">
        <span id="orientation-badge" class="card-tag">${ytId ? "YouTube HD" : "🎥 جاري فحص أبعاد الفيديو..."}</span>
        <span class="card-tag">${ytId ? "YouTube" : escapeHtml(sourceType || "DIRECT")}</span>
      </div>
      ${playerInner}
      <div id="player-lock-overlay" class="player-lock-banner hidden">
        <button class="pill-btn gold" onclick="togglePlayerLock(false)">🔓 إلغاء قفل الشاشة</button>
      </div>
    </div>

    ${ytId ? `
      <div class="yt-fallback-bar">
        <span>إذا واجهت قيود تشغيل على هذا المقطع داخل المتصفح، يمكنك إعادة المحاولة أو فتحه مباشرة في YouTube.</span>
        <div style="display:flex;gap:8px;flex-wrap:wrap;">
          <button class="pill-btn accent" onclick="reloadYoutubeIframe('${ytId}')">🔄 إعادة المحاولة</button>
          <a class="pill-btn gold" href="${escapeHtml(ytWatchUrl)}" target="_blank" rel="noopener">↗ فتح في YouTube</a>
        </div>
      </div>
    ` : ""}

    <div class="player-toolbar" id="player-controls-panel">
      ${!ytId ? `
        <div class="player-seek-row">
          <button id="play-pause-btn" class="pill-btn red" onclick="togglePlayPause()">⏸ إيقاف</button>
          <span id="time-cur" style="font-size:0.82rem;min-width:48px;">00:00</span>
          <input id="video-seek-bar" type="range" min="0" max="100" value="0" oninput="onSeekInput(this.value)" />
          <span id="time-dur" style="font-size:0.82rem;min-width:48px;">00:00</span>
        </div>
      ` : ""}
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        ${!ytId ? `
          <button class="pill-btn" onclick="seekVideo(-10)">⏪ -10ث</button>
          <button class="pill-btn" onclick="seekVideo(10)">+10ث ⏩</button>
          <select id="speed-select" class="cat-chip" onchange="setVideoSpeed(this.value)">
            <option value="0.5">0.5x</option>
            <option value="0.75">0.75x</option>
            <option value="1" selected>1.0x</option>
            <option value="1.25">1.25x</option>
            <option value="1.5">1.5x</option>
            <option value="2">2.0x</option>
          </select>
          <button id="fit-mode-btn" class="pill-btn" onclick="cycleVideoFit()">📐 احتواء</button>
          ${subtitlePath ? `<button id="sub-toggle-btn" class="pill-btn" onclick="toggleSubtitles()">💬 الترجمة: مفعلة</button>` : ""}
          <button class="pill-btn" onclick="togglePiP()">📺 نافذة مصغرة</button>
          <button class="pill-btn" onclick="togglePlayerLock(true)">🔒 قفل</button>
        ` : `<span class="card-tag new">YouTube HD</span>`}
        <button class="pill-btn accent" onclick="togglePlayerFullscreen()">⛶ ملء الشاشة</button>
      </div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;align-items:center;">
        ${dlInfo.visible ? `<button class="dl-btn ${dlInfo.isPaid ? "paid" : ""}" style="padding:7px 14px;font-size:0.84rem;" onclick="openFastDownloadModal('${type}', ${id}, '${escapeAttr(title)}', '${escapeAttr(dlLocalPath)}', 0)">⬇ ${dlInfo.isPaid ? "تحميل VIP" : "تحميل سريع"}</button>` : ""}
        <button class="pill-btn" onclick="toggleFavorite('${type}', ${id})">❤️ مفضلة</button>
        ${nextBtn}
      </div>
      ${!ytId ? `
        <div class="player-sliders-row">
          <label>☀️ السطوع <input id="bright-slider" type="range" min="50" max="150" value="100" oninput="applyVideoFilters()" /></label>
          <label>🎚 التباين <input id="contrast-slider" type="range" min="70" max="150" value="100" oninput="applyVideoFilters()" /></label>
          <label>🔊 الصوت <input id="vol-slider" type="range" min="0" max="100" value="100" oninput="setVideoVolume(this.value)" /></label>
        </div>
      ` : ""}
    </div>
    ${desc ? `<p style="color:var(--muted);margin-top:10px;line-height:1.7;">${escapeHtml(desc)}</p>` : ""}
  `;

  const videoEl = document.getElementById("lounge-video");
  if (videoEl) {
    videoEl.addEventListener("loadedmetadata", () => {
      const box = document.getElementById("player-shell-box");
      const badge = document.getElementById("orientation-badge");
      const isPortrait = videoEl.videoHeight > videoEl.videoWidth;
      if (box) {
        box.classList.toggle("portrait-video", isPortrait);
        box.classList.toggle("landscape-video", !isPortrait);
      }
      if (badge) {
        badge.textContent = isPortrait
          ? `📱 عمودي تلقائياً (${videoEl.videoWidth}×${videoEl.videoHeight})`
          : `🖥️ أفقي تلقائياً (${videoEl.videoWidth}×${videoEl.videoHeight})`;
      }
      const durEl = document.getElementById("time-dur");
      if (durEl) durEl.textContent = formatSec(videoEl.duration);
    });
    videoEl.addEventListener("timeupdate", () => {
      const curEl = document.getElementById("time-cur");
      const bar = document.getElementById("video-seek-bar");
      if (curEl) curEl.textContent = formatSec(videoEl.currentTime);
      if (bar && videoEl.duration > 0) bar.value = Math.floor((videoEl.currentTime / videoEl.duration) * 100);
    });
    videoEl.addEventListener("play", () => {
      const b = document.getElementById("play-pause-btn");
      if (b) b.textContent = "⏸ إيقاف";
    });
    videoEl.addEventListener("pause", () => {
      const b = document.getElementById("play-pause-btn");
      if (b) b.textContent = "▶ تشغيل";
    });
    videoEl.addEventListener("error", () => {
      const errDiv = document.createElement("div");
      errDiv.className = "empty-state";
      errDiv.innerHTML = `تعذر تشغيل الفيديو أو أن المحتوى مدفوع. <button class="pill-btn gold" style="margin-top:8px;" onclick="openAccountModal('code')">🔑 تفعيل اشتراك</button>`;
      view.appendChild(errDiv);
    });
  }
}

function togglePlayPause() {
  const v = document.getElementById("lounge-video");
  if (!v) return;
  if (v.paused) v.play().catch(() => {});
  else v.pause();
}
function onSeekInput(pct) {
  const v = document.getElementById("lounge-video");
  if (v && v.duration > 0) v.currentTime = (parseFloat(pct) / 100) * v.duration;
}
function seekVideo(delta) {
  const v = document.getElementById("lounge-video");
  if (v) v.currentTime = Math.max(0, (v.currentTime || 0) + delta);
}
function setVideoSpeed(val) {
  const v = document.getElementById("lounge-video");
  if (v) v.playbackRate = parseFloat(val) || 1.0;
}
function setVideoVolume(val) {
  const v = document.getElementById("lounge-video");
  if (v) v.volume = Math.max(0, Math.min(1, parseFloat(val) / 100));
}
function applyVideoFilters() {
  const v = document.getElementById("lounge-video");
  const b = document.getElementById("bright-slider")?.value || 100;
  const c = document.getElementById("contrast-slider")?.value || 100;
  if (v) v.style.filter = `brightness(${b}%) contrast(${c}%)`;
}
function cycleVideoFit() {
  const v = document.getElementById("lounge-video");
  const btn = document.getElementById("fit-mode-btn");
  if (!v) return;
  const modes = ["contain", "cover", "fill"];
  const labels = { contain: "📐 احتواء", cover: "📐 تكبير/ملء", fill: "📐 تمديد" };
  const idx = (modes.indexOf(state.videoFitMode) + 1) % modes.length;
  state.videoFitMode = modes[idx];
  v.style.objectFit = state.videoFitMode;
  if (btn) btn.textContent = labels[state.videoFitMode];
}
function toggleSubtitles() {
  const v = document.getElementById("lounge-video");
  const btn = document.getElementById("sub-toggle-btn");
  if (!v || !v.textTracks || v.textTracks.length === 0) return;
  const track = v.textTracks[0];
  const on = track.mode !== "showing";
  track.mode = on ? "showing" : "disabled";
  if (btn) btn.textContent = on ? "💬 الترجمة: مفعلة" : "💬 الترجمة: متوقفة";
}
function togglePlayerLock(lock) {
  state.playerLocked = lock;
  document.getElementById("player-lock-overlay")?.classList.toggle("hidden", !lock);
  document.getElementById("player-controls-panel")?.classList.toggle("hidden", lock);
}
async function togglePiP() {
  const v = document.getElementById("lounge-video");
  if (v && document.pictureInPictureEnabled) {
    try {
      if (document.pictureInPictureElement) await document.exitPictureInPicture();
      else await v.requestPictureInPicture();
    } catch (e) {}
  }
}
function togglePlayerFullscreen() {
  const box = document.getElementById("player-shell-box");
  if (!box) return;
  if (document.fullscreenElement) document.exitFullscreen().catch(() => {});
  else box.requestFullscreen?.().catch(() => {});
}

async function openLivePlayer(ch) {
  const perm = await checkStreamPermission("LIVE", ch.id);
  if (!perm.allowed) return;
  showSection("watch-view");
  const view = document.getElementById("watch-view");
  state.playingContext = { contentType: "LIVE", contentId: ch.id, contentTitle: ch.name };
  const isStudioMjpeg = (ch.sourceType || "").toUpperCase() === "STUDIO_MJPEG" || (ch.streamUrl || "").includes("/live/studio/screen.mjpg");
  state.isLiveStudioPlayerOpen = true;
  const ytId = (!isStudioMjpeg && (ch.sourceType === "YOUTUBE" || extractYoutubeId(ch.streamUrl))) ? extractYoutubeId(ch.streamUrl) : null;
  const inner = isStudioMjpeg
    ? `<img id="studio-mjpeg-stream" class="studio-mjpeg-img" src="/live/studio/screen.mjpg?t=${Date.now()}" alt="${escapeHtml(ch.name)}" onerror="this.onerror=null;this.src='/live/studio/frame.jpg?t=' + Date.now()" />`
    : ytId
      ? buildYoutubeIframeHtml(ytId, ch.name)
      : `<video id="lounge-video" controls autoplay playsinline src="${escapeHtml(ch.streamUrl)}"></video>`;

  const studioOverlayCfg = state.bootstrap?.studioOverlay;
  const showOverlay = isStudioMjpeg || (studioOverlayCfg && studioOverlayCfg.studioChannelId === ch.id);

  view.innerHTML = `
    <div class="section-head">
      <h2>🔴 ${escapeHtml(ch.name)}</h2>
      <button class="pill-btn red" onclick="state.isLiveStudioPlayerOpen=false; openLiveDirectory()">⬅ رجوع للقنوات</button>
    </div>
    <div class="player-shell landscape-video" id="player-shell-box">
      ${inner}
      <div id="live-studio-overlay-host" class="studio-overlay-layer">${showOverlay ? renderStudioOverlayHtml(studioOverlayCfg) : ""}</div>
    </div>
    ${ytId ? `
      <div class="yt-fallback-bar">
        <span>في حال لم يبدأ البث داخل المتصفح يمكنك فتحه مباشرة في YouTube.</span>
        <div style="display:flex;gap:8px;">
          <button class="pill-btn accent" onclick="reloadYoutubeIframe('${ytId}')">🔄 إعادة المحاولة</button>
          <a class="pill-btn gold" href="https://www.youtube.com/watch?v=${ytId}" target="_blank" rel="noopener">↗ فتح في YouTube</a>
        </div>
      </div>
    ` : ""}
    <div class="player-toolbar">
      <div>${escapeHtml(ch.description || "")} — التصنيف: ${escapeHtml(ch.categoryGroup || "عامة")} • الصيغة: ${escapeHtml(ch.sourceType)}</div>
      <button class="pill-btn accent" onclick="togglePlayerFullscreen()">⛶ ملء الشاشة</button>
    </div>
  `;
}

async function openAudioPlayer(a) {
  const perm = await checkStreamPermission("AUDIO", a.id);
  if (!perm.allowed) return;
  showSection("watch-view");
  const view = document.getElementById("watch-view");
  const ytId = (a.sourceType === "YOUTUBE" || extractYoutubeId(a.audioUrl)) ? extractYoutubeId(a.audioUrl) : null;
  const url = `/media/stream/AUDIO/${a.id}?token=${encodeURIComponent(state.token)}`;
  const dlInfo = getDownloadButtonMeta(a, Boolean(a.audioPath) && !ytId);
  state.playingContext = { contentType: "AUDIO", contentId: a.id, contentTitle: a.title };
  state.isLiveStudioPlayerOpen = false;
  view.innerHTML = `
    <div class="section-head">
      <h2>🎧 ${escapeHtml(a.title)}</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ رجوع</button>
    </div>
    <div class="episodes-strip-box">
      <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;flex-wrap:wrap;margin-bottom:12px;">
        <div><strong>${escapeHtml(a.artistOrReciter)}</strong> — ${escapeHtml(a.albumOrSurah)}</div>
        ${dlInfo.visible ? `<button class="dl-btn ${dlInfo.isPaid ? "paid" : ""}" style="padding:7px 14px;font-size:0.84rem;" onclick="openFastDownloadModal('AUDIO', ${a.id}, '${escapeAttr(a.title)}', '${escapeAttr(a.audioPath || "")}', 0)">⬇ ${dlInfo.isPaid ? "تحميل VIP" : "تحميل سريع"}</button>` : ""}
      </div>
      ${ytId
        ? `<div class="player-shell landscape-video">${buildYoutubeIframeHtml(ytId, a.title)}</div>`
        : `<audio controls autoplay style="width:100%;" src="${url}"></audio>`}
    </div>
  `;
}

function openBookViewer(b) {
  showSection("watch-view");
  const view = document.getElementById("watch-view");
  const inlineUrl = `/media/asset?path=${encodeURIComponent(b.filePath)}&token=${encodeURIComponent(state.token)}`;
  const dlInfo = getDownloadButtonMeta(b, Boolean(b.filePath));
  state.isLiveStudioPlayerOpen = false;
  view.innerHTML = `
    <div class="section-head">
      <h2>📚 ${escapeHtml(b.title)}</h2>
      <button class="pill-btn red" onclick="navigateHome()">⬅ رجوع</button>
    </div>
    <div class="player-toolbar" style="margin-bottom:12px;">
      <div>المؤلف: ${escapeHtml(b.author || "-")} | ${escapeHtml(b.description || "")}</div>
      ${dlInfo.visible ? `<button class="dl-btn ${dlInfo.isPaid ? "paid" : ""}" style="padding:8px 16px;font-size:0.86rem;" onclick="openFastDownloadModal('BOOK', ${b.id}, '${escapeAttr(b.title)}', '${escapeAttr(b.filePath || "")}', ${b.fileSizeBytes || 0})">⬇ تحميل الكتاب (${formatBytes(b.fileSizeBytes)})</button>` : ""}
    </div>
    <iframe src="${inlineUrl}" style="width:100%;height:72vh;border-radius:16px;border:1px solid var(--border);background:#fff;"></iframe>
  `;
}

/* Luxury App Store Detail View + Animated XHR Download Progress */
function openAppDownloadById(appId) {
  const app = (state.catalog?.androidApps || []).find(x => x.id === appId);
  if (app) openAppDownload(app);
}

function openAppDownload(app) {
  showSection("watch-view");
  const view = document.getElementById("watch-view");
  const iconSrc = app.iconPath ? `/media/asset?path=${encodeURIComponent(app.iconPath)}` : "/assets/logo-default.jpg";
  let shots = [];
  try { shots = JSON.parse(app.screenshotsJson || "[]"); } catch (e) {}

  view.innerHTML = `
    <div class="section-head">
      <h2>📱 متجر تطبيقات ABOTALAL</h2>
      <button class="pill-btn red" onclick="openAppStoreSection()">⬅ العودة للمتجر</button>
    </div>

    <div class="store-detail-hero">
      <div class="store-detail-header">
        <img src="${iconSrc}" class="store-detail-icon" alt="${escapeHtml(app.name)}" />
        <div style="flex:1;min-width:200px;">
          <div style="display:flex;gap:8px;align-items:center;flex-wrap:wrap;">
            <h1 style="margin:0;font-size:1.65rem;font-weight:900;">${escapeHtml(app.name)}</h1>
            ${app.hasUpdate ? `<span class="card-tag new">تحديث جديد متاح</span>` : ""}
          </div>
          <div style="color:var(--gold);font-weight:700;margin-top:4px;">${escapeHtml(app.developer || "مطور معتمد")} • ${escapeHtml(app.subCategory || "تطبيقات")}</div>
          ${app.packageName ? `<div style="color:var(--muted);font-size:0.78rem;margin-top:2px;">${escapeHtml(app.packageName)}</div>` : ""}
        </div>
        <button id="apk-dl-btn" class="pill-btn gold" style="padding:12px 24px;font-size:1rem;" onclick="startAppApkDownload(${app.id})">
          ⬇ تحميل APK الآن
        </button>
      </div>

      <div class="store-stats-bar">
        <div><div class="m-val">v${escapeHtml(app.versionName || "1.0")}</div><div class="m-lbl">الإصدار</div></div>
        <div><div class="m-val">${formatBytes(app.fileSizeBytes)}</div><div class="m-lbl">الحجم الفعلي</div></div>
        <div><div id="app-dl-count-val" class="m-val">${app.downloadCount || 0}</div><div class="m-lbl">التحميلات</div></div>
        <div><div class="m-val">${app.accessType === "PAID" ? "مدفوع" : "مجاني"}</div><div class="m-lbl">الترخيص</div></div>
      </div>

      <div id="apk-dl-progress-box" class="dl-progress-wrap hidden">
        <div style="display:flex;justify-content:space-between;font-size:0.86rem;font-weight:800;">
          <span id="apk-dl-status-txt">جاري تجهيز التحميل...</span>
          <span id="apk-dl-pct-txt">0%</span>
        </div>
        <div class="dl-progress-track"><div id="apk-dl-fill" class="dl-progress-fill"></div></div>
      </div>
    </div>

    ${(app.hasUpdate || app.changelog) ? `
      <div class="episodes-strip-box" style="border-color:var(--gold);">
        <h3 style="margin-top:0;color:var(--gold);">🆕 ما الجديد في التحديث v${escapeHtml(app.versionName)}</h3>
        <p style="margin:0;line-height:1.7;">${escapeHtml(app.changelog || "تحسينات في الأداء وإصلاحات جديدة.")}</p>
      </div>
    ` : ""}

    ${shots.length ? `
      <div class="episodes-strip-box">
        <h3 style="margin-top:0;">🖼️ لقطات شاشة التطبيق</h3>
        <div class="screenshots-strip">
          ${shots.map(s => `<img src="/media/asset?path=${encodeURIComponent(s)}" alt="${escapeHtml(app.name)}" />`).join("")}
        </div>
      </div>
    ` : ""}

    <div class="episodes-strip-box">
      <h3 style="margin-top:0;">📄 حول التطبيق</h3>
      <p style="margin:0;line-height:1.8;color:var(--muted);">${escapeHtml(app.description || "لا يوجد وصف إضافي مسجل لهذا التطبيق.")}</p>
    </div>
  `;
}

async function startAppApkDownload(appId) {
  const app = (state.catalog?.androidApps || []).find(x => x.id === appId);
  if (!app || !app.filePath) {
    alert("ملف APK غير متوفر حالياً على وحدة التخزين.");
    return;
  }
  const box = document.getElementById("apk-dl-progress-box");
  const fill = document.getElementById("apk-dl-fill");
  const pctEl = document.getElementById("apk-dl-pct-txt");
  const statusEl = document.getElementById("apk-dl-status-txt");
  const btn = document.getElementById("apk-dl-btn");

  box?.classList.remove("hidden");
  if (btn) btn.disabled = true;

  const url = `/media/asset?path=${encodeURIComponent(app.filePath)}&token=${encodeURIComponent(state.token)}&type=APP&id=${app.id}&download=1`;

  const xhr = new XMLHttpRequest();
  xhr.open("GET", url, true);
  xhr.responseType = "blob";
  xhr.onprogress = (ev) => {
    const total = ev.total || app.fileSizeBytes || 0;
    const pct = total > 0 ? Math.min(100, Math.round((ev.loaded / total) * 100)) : 50;
    if (fill) fill.style.width = `${pct}%`;
    if (pctEl) pctEl.textContent = `${pct}%`;
    if (statusEl) statusEl.textContent = `جاري التحميل... ${formatBytes(ev.loaded)} / ${formatBytes(total)}`;
  };
  xhr.onload = async () => {
    if (btn) btn.disabled = false;
    if (xhr.status === 403) {
      if (statusEl) statusEl.textContent = "تم رفض التحميل: تحقق من صلاحيات الحساب أو الاشتراك";
      openAccountModal("code", "تحميل التطبيقات مقيد أو يتطلب اشتراكاً مفعلاً");
      return;
    }
    if (xhr.status >= 200 && xhr.status < 300) {
      if (fill) fill.style.width = "100%";
      if (pctEl) pctEl.textContent = "100%";
      if (statusEl) statusEl.textContent = "✓ اكتمل التحميل بنجاح!";
      const blobUrl = URL.createObjectURL(xhr.response);
      const a = document.createElement("a");
      a.href = blobUrl;
      a.download = `${(app.name || "app").replace(/\s+/g, "_")}-v${app.versionName || "1"}.apk`;
      document.body.appendChild(a);
      a.click();
      a.remove();
      setTimeout(() => URL.revokeObjectURL(blobUrl), 5000);
      await loadCatalog();
      const updated = (state.catalog?.androidApps || []).find(x => x.id === appId);
      const countEl = document.getElementById("app-dl-count-val");
      if (updated && countEl) countEl.textContent = updated.downloadCount;
    } else {
      if (statusEl) statusEl.textContent = "تعذر إكمال التحميل";
    }
  };
  xhr.onerror = () => {
    if (btn) btn.disabled = false;
    if (statusEl) statusEl.textContent = "انقطع الاتصال أثناء التحميل";
  };
  xhr.send();
}

async function toggleFavorite(contentType, contentId) {
  await fetch("/api/v1/viewer/favorite", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ sessionToken: state.token, contentType, contentId })
  });
  await loadCatalog();
}

function connectWebSocket() {
  const proto = location.protocol === "https:" ? "wss:" : "ws:";
  const ws = new WebSocket(`${proto}//${location.host}/ws/lounge?token=${encodeURIComponent(state.token)}`);
  state.ws = ws;
  ws.onopen = () => {
    document.getElementById("ws-status-text").textContent = "متصل فوري (WebSocket)";
  };
  ws.onmessage = (ev) => {
    try {
      const env = JSON.parse(ev.data);
      if (env.type === "chat_message") {
        appendChatMessage(JSON.parse(env.payloadJson));
      } else if (env.type === "notification_push") {
        const n = JSON.parse(env.payloadJson);
        showToastNotification(n);
        prependDrawerNotification(n);
      } else if (env.type === "theme_updated") {
        const data = JSON.parse(env.payloadJson);
        const identity = data.identity ? JSON.parse(data.identity) : state.bootstrap.identity;
        const occasion = data.occasion ? JSON.parse(data.occasion) : state.bootstrap.occasion;
        const sliderConfig = data.sliderConfig ? JSON.parse(data.sliderConfig) : state.bootstrap.sliderConfig;
        const heroSlides = data.heroSlides ? JSON.parse(data.heroSlides) : state.bootstrap.heroSlides;
        const episodeDisplay = data.episodeDisplay ? JSON.parse(data.episodeDisplay) : state.bootstrap.episodeDisplay;
        const iconConfig = data.iconConfig ? JSON.parse(data.iconConfig) : state.bootstrap.iconConfig;
        const fallbackImages = data.fallbackImages ? JSON.parse(data.fallbackImages) : state.bootstrap.fallbackImages;
        const studioOverlay = data.studioOverlay ? JSON.parse(data.studioOverlay) : state.bootstrap.studioOverlay;
        const viewerControl = data.viewerControl ? JSON.parse(data.viewerControl) : state.bootstrap.viewerControl;

        state.bootstrap.identity = identity;
        state.bootstrap.occasion = occasion;
        state.bootstrap.sliderConfig = sliderConfig;
        state.bootstrap.heroSlides = heroSlides;
        state.bootstrap.episodeDisplay = episodeDisplay;
        state.bootstrap.iconConfig = iconConfig;
        state.bootstrap.fallbackImages = fallbackImages;
        state.bootstrap.studioOverlay = studioOverlay;
        state.bootstrap.viewerControl = viewerControl;

        applyIdentityAndTheme(identity, occasion, iconConfig, episodeDisplay);
        updateLiveStudioOverlayDom(studioOverlay);
        loadCatalog().then(() => {
          if (!document.getElementById("home-view").classList.contains("hidden")) renderHome();
        });
      } else if (env.type === "studio_overlay_updated") {
        const studioOverlay = JSON.parse(env.payloadJson);
        if (state.bootstrap) state.bootstrap.studioOverlay = studioOverlay;
        updateLiveStudioOverlayDom(studioOverlay);
      } else if (env.type === "viewer_control_updated") {
        const viewerControl = JSON.parse(env.payloadJson);
        if (state.bootstrap) state.bootstrap.viewerControl = viewerControl;
        if (!document.getElementById("home-view").classList.contains("hidden")) renderHome();
      } else if (env.type === "force_disconnect") {
        showBlocked(env.payloadJson || "تم إنهاء جلستك من قبل الإدارة.");
      }
    } catch (e) {}
  };
  ws.onclose = () => {
    document.getElementById("ws-status-text").textContent = "جاري إعادة الاتصال...";
    setTimeout(connectWebSocket, 4000);
  };
}

async function loadChatHistory() {
  const res = await fetch(`/api/v1/chat/history?token=${encodeURIComponent(state.token)}`);
  const msgs = await res.json();
  const box = document.getElementById("chat-messages");
  box.innerHTML = "";
  msgs.forEach(appendChatMessage);
}

function appendChatMessage(msg) {
  const box = document.getElementById("chat-messages");
  const isViewer = msg.senderType === "VIEWER";
  const div = document.createElement("div");
  div.className = `chat-msg ${isViewer ? "viewer" : "admin"}`;
  div.innerHTML = `<div class="sender">${escapeHtml(msg.senderName)}</div><div>${escapeHtml(msg.body)}</div>`;
  box.appendChild(div);
  box.scrollTop = box.scrollHeight;
  if (!state.chatOpen && !isViewer) {
    state.unreadChat++;
    const badge = document.getElementById("chat-badge");
    badge.textContent = state.unreadChat;
    badge.classList.remove("hidden");
  }
}

async function sendChatMessage(e) {
  e.preventDefault();
  const input = document.getElementById("chat-input");
  const body = input.value.trim();
  if (!body) return;
  input.value = "";
  if (state.ws && state.ws.readyState === WebSocket.OPEN) {
    state.ws.send(JSON.stringify({ type: "chat_send", payloadJson: body }));
  } else {
    await fetch("/api/v1/chat/send", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ sessionToken: state.token, body })
    });
  }
}

function toggleChatDrawer(open) {
  state.chatOpen = open;
  document.getElementById("chat-drawer").classList.toggle("hidden", !open);
  if (open) {
    toggleNotifDrawer(false);
    state.unreadChat = 0;
    document.getElementById("chat-badge").classList.add("hidden");
  }
}

/* Clickable Notifications + Close Button + Drawer + Browser Notification API */
function toggleNotifDrawer(forceState) {
  const next = typeof forceState === "boolean" ? forceState : !state.notifDrawerOpen;
  state.notifDrawerOpen = next;
  document.getElementById("notif-drawer").classList.toggle("hidden", !next);
  if (next) {
    toggleChatDrawer(false);
    document.getElementById("notif-badge").classList.add("hidden");
  }
}

function renderNotificationDrawerList(list) {
  const box = document.getElementById("notif-list");
  if (!box) return;
  if (!list.length) {
    box.innerHTML = `<div class="empty-state" style="padding:20px;">لا توجد إشعارات حالياً</div>`;
    return;
  }
  box.innerHTML = "";
  list.forEach(n => {
    const el = document.createElement("div");
    el.className = "notif-item-card";
    el.innerHTML = `<strong style="color:var(--gold);">${escapeHtml(n.title)}</strong><div style="font-size:0.84rem;margin-top:4px;color:var(--muted);">${escapeHtml(n.body)}</div>`;
    el.onclick = () => {
      toggleNotifDrawer(false);
      handleNotificationClick(n);
    };
    box.appendChild(el);
  });
  const badge = document.getElementById("notif-badge");
  if (badge && list.length > 0) {
    badge.textContent = list.length;
    badge.classList.remove("hidden");
  }
}

function prependDrawerNotification(n) {
  if (!state.bootstrap) return;
  const list = [n, ...(state.bootstrap.activeNotifications || [])].slice(0, 20);
  state.bootstrap.activeNotifications = list;
  renderNotificationDrawerList(list);
}

function showToastNotification(n) {
  const stack = document.getElementById("notification-stack");
  const toast = document.createElement("div");
  toast.className = "notif-toast";
  toast.style.background = n.accentColorHex || "#0b46c4";
  toast.style.color = n.textColorHex || "#F8FAFC";
  toast.innerHTML = `
    <button class="notif-close-btn" title="إغلاق الإشعار">✕</button>
    <strong>${escapeHtml(n.title)}</strong>
    <div style="font-size:0.84rem;margin-top:4px;">${escapeHtml(n.body)}</div>
    ${n.targetContentId > 0 ? `<div style="font-size:0.74rem;margin-top:4px;opacity:0.9;">اضغط للفتح مباشرة ⬅</div>` : ""}
  `;
  toast.querySelector(".notif-close-btn").addEventListener("click", (ev) => {
    ev.stopPropagation();
    toast.remove();
  });
  toast.addEventListener("click", () => {
    toast.remove();
    handleNotificationClick(n);
  });
  stack.appendChild(toast);
  setTimeout(() => toast.remove(), (n.displayDurationSec || 9) * 1000);

  if (typeof Notification !== "undefined" && Notification.permission === "granted") {
    try {
      const sysNotif = new Notification(n.title, { body: n.body });
      sysNotif.onclick = () => { window.focus(); handleNotificationClick(n); };
    } catch (e) {}
  }
}

function enableBrowserNotifications() {
  if (typeof Notification === "undefined") return;
  Notification.requestPermission().then(res => {
    if (res === "granted") alert("تم تفعيل إشعارات المتصفح بنجاح!");
  });
}

function handleNotificationClick(n) {
  if (!n) return;
  const t = (n.targetContentType || "").toUpperCase();
  const id = Number(n.targetContentId || 0);
  if (t && id > 0) {
    if (t === "EPISODE") {
      const dto = (state.catalog?.recentEpisodes || []).find(x => x.episode.id === id);
      if (dto) openRecentEpisode(dto.episode.id, dto.episode.seriesId);
      else openNewEpisodesPage();
    } else {
      openContent(t, id);
    }
    return;
  }
  if (n.targetCategoryId) {
    selectCategory(n.targetCategoryId);
  }
}

async function sendHeartbeat() {
  const vid = document.getElementById("lounge-video");
  const ctx = state.playingContext || {};
  try {
    const res = await fetch("/api/v1/viewer/heartbeat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        sessionToken: state.token,
        playbackState: vid ? (vid.paused ? "PAUSED" : "WATCHING") : "BROWSING",
        contentType: ctx.contentType || "",
        contentId: ctx.contentId || 0,
        contentTitle: ctx.contentTitle || "",
        positionSec: vid ? Math.floor(vid.currentTime || 0) : 0,
        durationSec: vid ? Math.floor(vid.duration || 0) : 0,
        elapsedWatchSec: vid && !vid.paused ? 20 : 0
      })
    });
    const data = await res.json();
    if (data.isBlocked) showBlocked("تم حظر وصول هذا الجهاز.");
  } catch (e) {}
}

/* Account, Subscription Code & Viewer Login Modal */
function openAccountModal(defaultTab = "code", infoBanner = "") {
  document.getElementById("account-modal").classList.remove("hidden");
  switchAccountTab(defaultTab);
  refreshAccountPanels(infoBanner);
}

function closeAccountModal() {
  document.getElementById("account-modal").classList.add("hidden");
}

function switchAccountTab(tab) {
  ["code", "login", "profile"].forEach(k => {
    document.getElementById(`acc-panel-${k}`)?.classList.toggle("hidden", k !== tab);
    document.getElementById(`acc-tab-${k}`)?.classList.toggle("active", k === tab);
  });
}

function refreshAccountPanels(infoBanner = "") {
  const v = state.bootstrap?.viewer || {};
  const expTxt = v.expiresAt > 0 ? new Date(v.expiresAt).toLocaleString("ar") : "غير محدد";
  const subSummary = document.getElementById("acc-sub-summary");
  if (subSummary) {
    subSummary.innerHTML = `
      ${infoBanner ? `<div style="color:var(--gold);font-weight:800;margin-bottom:6px;">⚠️ ${escapeHtml(infoBanner)}</div>` : ""}
      <div>النوع: <strong>${escapeHtml(v.subscriptionType || "FREE")}</strong> (${v.hasActivePaidSubscription ? "✅ مفعّل" : "مجاني"})</div>
      ${v.activatedCode ? `<div>الكود المستخدم: <strong>${escapeHtml(v.activatedCode)}</strong></div>` : ""}
      ${v.expiresAt > 0 ? `<div>ينتهي في: <strong>${escapeHtml(expTxt)}</strong></div>` : ""}
    `;
  }
  const nameInp = document.getElementById("profile-name-input");
  if (nameInp) nameInp.value = v.displayName || "";

  const statsBox = document.getElementById("profile-stats-box");
  if (statsBox) {
    const mins = Math.floor((v.totalWatchSeconds || 0) / 60);
    statsBox.innerHTML = `
      <div>الاسم: <strong>${escapeHtml(v.displayName || "مشاهد")}</strong></div>
      <div>إجمالي وقت المشاهدة: <strong>${mins} دقيقة</strong> | تحميل التطبيقات: <strong>${v.canDownloadApps ? "مسموح" : "مقيد"}</strong></div>
    `;
  }

  const histBox = document.getElementById("profile-history-list");
  if (histBox) {
    const hist = state.catalog?.watchHistory || [];
    histBox.innerHTML = hist.length
      ? `<div style="font-weight:800;font-size:0.84rem;color:var(--gold);">سجل المشاهدة الأخيرة:</div>` +
        hist.slice(0, 8).map(h => `<div style="font-size:0.8rem;color:var(--muted);">▶ ${escapeHtml(h.contentTitle || h.contentType)}</div>`).join("")
      : `<div style="font-size:0.8rem;color:var(--muted);">لا يوجد سجل مشاهدة بعد.</div>`;
  }
}

async function submitRedeemCode() {
  const inp = document.getElementById("redeem-code-input");
  const fb = document.getElementById("redeem-feedback");
  const code = inp.value.trim();
  if (!code) return;
  const res = await fetch("/api/v1/subscription/redeem", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ sessionToken: state.token, code })
  });
  const data = await res.json();
  fb.classList.remove("hidden", "ok", "err");
  fb.classList.add(data.ok ? "ok" : "err");
  fb.textContent = data.message || (data.ok ? "تم التفعيل!" : "فشل التفعيل");
  if (data.ok && data.viewer) {
    state.bootstrap.viewer = data.viewer;
    refreshViewerBadges(data.viewer);
    refreshAccountPanels();
    inp.value = "";
  }
}

async function submitViewerLogin() {
  const phone = document.getElementById("login-phone-input").value.trim();
  const password = document.getElementById("login-pass-input").value;
  const fb = document.getElementById("login-feedback");
  if (!phone || !password) return;

  const res = await fetch("/api/v1/auth/login", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ sessionToken: state.token, phoneNumber: phone, password })
  });
  const data = await res.json();
  fb.classList.remove("hidden", "ok", "err");
  fb.classList.add(data.ok ? "ok" : "err");
  fb.textContent = data.message || (data.ok ? "تم تسجيل الدخول!" : "فشل تسجيل الدخول");
  if (data.ok && data.viewer) {
    state.bootstrap.viewer = data.viewer;
    state.token = data.viewer.sessionToken;
    localStorage.setItem(TOKEN_KEY, state.token);
    refreshViewerBadges(data.viewer);
    await loadCatalog();
    refreshAccountPanels();
    connectWebSocket();
  }
}

async function saveProfileName() {
  const val = document.getElementById("profile-name-input").value.trim();
  if (!val) return;
  const res = await fetch("/api/v1/viewer/profile", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ sessionToken: state.token, displayName: val })
  });
  if (res.ok) {
    state.bootstrap.viewer.displayName = val;
    refreshViewerBadges(state.bootstrap.viewer);
    refreshAccountPanels("تم تحديث الاسم بنجاح");
  }
}

function showBlocked(reason) {
  document.getElementById("blocked-reason").textContent = reason;
  document.getElementById("blocked-overlay").classList.remove("hidden");
}

function formatBytes(b) {
  if (!b || b <= 0) return "0 MB";
  const mb = b / (1024 * 1024);
  if (mb >= 1024) return `${(mb / 1024).toFixed(2)} GB`;
  return `${mb.toFixed(1)} MB`;
}

function formatSec(s) {
  if (!s || isNaN(s)) return "00:00";
  const m = Math.floor(s / 60);
  const r = Math.floor(s % 60);
  return `${String(m).padStart(2, "0")}:${String(r).padStart(2, "0")}`;
}

function escapeHtml(str) {
  return String(str).replace(/[&<>"']/g, m => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", "\"": "&quot;", "'": "&#039;" }[m]));
}

function escapeAttr(str) {
  return String(str || "").replace(/\\/g, "\\\\").replace(/'/g, "\\'").replace(/"/g, "&quot;");
}

function getFallbackImageUrl(sectionType) {
  const fb = state.bootstrap?.fallbackImages || {};
  const t = String(sectionType || "").toUpperCase();
  let path = "";
  if (t === "SERIES" || t === "ANIME") path = fb.defaultSeriesPosterPath;
  else if (t === "MOVIES" || t === "MOVIE") path = fb.defaultMoviePosterPath;
  else if (t === "EPISODES" || t === "EPISODE") path = fb.defaultEpisodeThumbPath;
  else if (t === "PROGRAMS" || t === "PROGRAM" || t === "WRESTLING" || t === "VARIETY_COMEDY") path = fb.defaultProgramPosterPath;
  else if (t === "LIVE" || t === "LIVE_TV" || t === "CHANNEL") path = fb.defaultLiveLogoPath;
  else if (t === "AUDIO" || t === "QURAN") path = fb.defaultAudioCoverPath;
  else if (t === "BOOKS" || t === "BOOK" || t === "CULTURAL_LIBRARY") path = fb.defaultBookCoverPath;
  else if (t === "APPS" || t === "APP") path = fb.defaultAppIconPath;
  if (!path) path = fb.globalFallbackPath || "";
  return path ? `/media/asset?path=${encodeURIComponent(path)}` : "/assets/logo-default.jpg";
}

function buildYoutubeIframeHtml(ytId, title = "YouTube Video") {
  const origin = encodeURIComponent(window.location.origin);
  const src = `https://www.youtube.com/embed/${ytId}?autoplay=1&rel=0&playsinline=1&enablejsapi=1&origin=${origin}`;
  return `<iframe id="yt-embed-iframe" title="${escapeHtml(title)}" src="${src}" allow="autoplay; encrypted-media; picture-in-picture; fullscreen" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe>`;
}

function reloadYoutubeIframe(ytId) {
  const el = document.getElementById("yt-embed-iframe");
  if (!el) return;
  const origin = encodeURIComponent(window.location.origin);
  el.src = `https://www.youtube.com/embed/${ytId}?autoplay=1&rel=0&playsinline=1&enablejsapi=1&origin=${origin}&r=${Date.now()}`;
}

function findMediaItemByTypeAndId(type, id) {
  const c = state.catalog;
  const t = String(type || "").toUpperCase();
  if (t === "EPISODE") return (state.currentSeries?.episodes || []).find(x => x.id === id) || null;
  if (!c) return null;
  if (t === "MOVIE" || t === "MOVIES") return c.movies.find(x => x.id === id) || null;
  if (t === "PROGRAM" || t === "PROGRAMS") return c.programs.find(x => x.id === id) || null;
  if (t === "AUDIO") return c.audioFiles.find(x => x.id === id) || null;
  if (t === "BOOK" || t === "BOOKS") return c.books.find(x => x.id === id) || null;
  if (t === "APP" || t === "APPS") return c.androidApps.find(x => x.id === id) || null;
  return null;
}

function getDownloadButtonMeta(item, hasLocalFile = true) {
  if (!hasLocalFile) return { visible: false, isPaid: false };
  const globalOn = state.bootstrap?.downloadsGlobalEnabled !== false;
  const globalMode = String(state.bootstrap?.downloadsDefaultMode || "FREE").toUpperCase();
  if (!globalOn || globalMode === "DISABLED") return { visible: false, isPaid: false };
  if (item && item.downloadEnabled === false) return { visible: false, isPaid: false };
  const itemMode = String(item?.downloadAccessType || "INHERIT").toUpperCase();
  const effectiveMode = itemMode === "INHERIT" ? globalMode : itemMode;
  if (effectiveMode === "DISABLED") return { visible: false, isPaid: false };
  return { visible: true, isPaid: effectiveMode === "PAID" };
}

function renderStudioOverlayHtml(cfg) {
  if (!cfg || cfg.showOverlaysOnStream === false) return "";
  let html = "";
  if (cfg.isLiveOnAir) {
    html += `<div class="studio-on-air-pill"><span class="studio-on-air-dot"></span> بث مباشر</div>`;
  }
  if (cfg.logoEnabled) {
    const logoSrc = cfg.logoPath
      ? `/media/asset?path=${encodeURIComponent(cfg.logoPath)}`
      : (state.bootstrap?.identity?.logoPath ? `/media/asset?path=${encodeURIComponent(state.bootstrap.identity.logoPath)}` : "/assets/logo-default.jpg");
    const size = Math.max(32, Math.min(140, cfg.logoSizeDp || 56));
    const rad = cfg.logoCornerRadiusDp ?? 12;
    const opacity = typeof cfg.logoOpacity === "number" ? cfg.logoOpacity : 0.92;
    const anim = cfg.logoAnimation || "PULSE";
    html += `
      <div class="studio-logo-badge pos-${cfg.logoPosition || "TOP_RIGHT"} studio-logo-anim-${anim}"
           style="width:${size}px;height:${size}px;border-radius:${rad}px;opacity:${opacity};">
        <img src="${logoSrc}" alt="شعار الاستوديو" />
      </div>`;
  }
  if (cfg.overlayMediaEnabled && cfg.overlayMediaPath && cfg.overlayMediaType !== "NONE" && cfg.overlayMediaType !== "AUDIO") {
    const mSrc = `/media/asset?path=${encodeURIComponent(cfg.overlayMediaPath)}`;
    const size = Math.max(70, Math.min(240, cfg.overlayMediaSizeDp || 120));
    const pos = cfg.overlayMediaPosition || "BOTTOM_LEFT";
    const inner = cfg.overlayMediaType === "VIDEO"
      ? `<video src="${mSrc}" autoplay loop muted playsinline></video>`
      : `<img src="${mSrc}" alt="وسائط الاستوديو" />`;
    html += `<div class="studio-pip-media pos-${pos}" style="width:${size}px;height:${Math.round(size * 0.62)}px;">${inner}</div>`;
  }
  if (cfg.lowerThirdEnabled && (cfg.lowerThirdTitle || cfg.lowerThirdSubtitle)) {
    html += `
      <div class="studio-lower-third">
        <div class="studio-lower-third-title">${escapeHtml(cfg.lowerThirdTitle || "")}</div>
        ${cfg.lowerThirdSubtitle ? `<div class="studio-lower-third-sub">${escapeHtml(cfg.lowerThirdSubtitle)}</div>` : ""}
      </div>`;
  }
  if (cfg.tickerEnabled && Array.isArray(cfg.tickerItems) && cfg.tickerItems.length > 0) {
    const joined = cfg.tickerItems.map(t => escapeHtml(t)).join(" &nbsp;&nbsp;•&nbsp;&nbsp; ");
    const speed = Math.max(25, Math.min(200, cfg.tickerSpeedPxPerSec || 70));
    const dur = Math.max(8, Math.round(1400 / speed));
    const fontWeight = cfg.tickerFontWeight === "NORMAL" ? 400 : cfg.tickerFontWeight === "MEDIUM" ? 600 : 800;
    html += `
      <div class="studio-ticker-bar pos-${cfg.tickerPosition || "BOTTOM"}" style="background:${cfg.tickerBgColorHex || "#0A1B4D"};">
        ${cfg.tickerBadgeText ? `<div class="studio-ticker-badge" style="background:${cfg.tickerAccentColorHex || "#DC2626"};">${escapeHtml(cfg.tickerBadgeText)}</div>` : ""}
        <div class="studio-ticker-viewport">
          <div class="studio-ticker-track dir-${cfg.tickerDirection || "RTL"}"
               style="--ticker-dur:${dur}s;color:${cfg.tickerTextColorHex || "#FFFFFF"};font-size:${cfg.tickerFontSizeSp || 14}px;font-weight:${fontWeight};">
            ${joined}
          </div>
        </div>
      </div>`;
  }
  return html;
}

function updateLiveStudioOverlayDom(cfg) {
  const host = document.getElementById("live-studio-overlay-host");
  if (!host || !state.isLiveStudioPlayerOpen) return;
  host.innerHTML = renderStudioOverlayHtml(cfg);
}

async function openFastDownloadModal(contentType, contentId, title, relPath, fallbackSizeBytes = 0) {
  if (state.activeDownloadXhr) {
    try { state.activeDownloadXhr.abort(); } catch (e) {}
    state.activeDownloadXhr = null;
  }
  const modal = document.getElementById("download-modal");
  const titleEl = document.getElementById("dl-modal-title");
  const subEl = document.getElementById("dl-modal-sub");
  const pctEl = document.getElementById("dl-modal-pct");
  const sizeEl = document.getElementById("dl-modal-size");
  const speedEl = document.getElementById("dl-modal-speed");
  const fillEl = document.getElementById("dl-modal-fill");
  const statusEl = document.getElementById("dl-modal-status");
  const fbEl = document.getElementById("dl-modal-feedback");
  const authBtn = document.getElementById("dl-modal-auth-btn");
  const cancelBtn = document.getElementById("dl-modal-cancel-btn");
  const closeBtn = document.getElementById("dl-modal-close-btn");

  modal.classList.remove("hidden");
  titleEl.textContent = `⬇ تحميل: ${title}`;
  subEl.textContent = "جاري التحقق من صلاحية التحميل من الخادم...";
  pctEl.textContent = "0%";
  sizeEl.textContent = "0 MB";
  speedEl.textContent = "0 MB/s";
  fillEl.style.width = "0%";
  statusEl.textContent = "جاري الفحص...";
  fbEl.classList.add("hidden");
  authBtn.classList.add("hidden");
  cancelBtn.classList.remove("hidden");
  closeBtn.classList.add("hidden");

  try {
    const chkRes = await fetch(`/api/v1/download/check/${contentType}/${contentId}?token=${encodeURIComponent(state.token)}`);
    const chk = await chkRes.json();
    if (!chk.allowed) {
      statusEl.textContent = chk.reason || "التحميل غير مسموح لهذا المحتوى.";
      fbEl.className = "acc-feedback err";
      fbEl.textContent = chk.reason || "ممنوع من الإدارة";
      fbEl.classList.remove("hidden");
      if (chk.requiresCode) authBtn.classList.remove("hidden");
      cancelBtn.classList.add("hidden");
      closeBtn.classList.remove("hidden");
      return;
    }

    const totalExpected = chk.fileSizeBytes || fallbackSizeBytes || 0;
    const dlUrl = chk.downloadUrl
      ? `${chk.downloadUrl}${chk.downloadUrl.includes("?") ? "&" : "?"}token=${encodeURIComponent(state.token)}`
      : `/media/asset?path=${encodeURIComponent(relPath)}&token=${encodeURIComponent(state.token)}&type=${contentType}&id=${contentId}&download=1`;
    const fileName = chk.fileName || `${title.replace(/\s+/g, "_")}.mp4`;

    subEl.textContent = `${chk.accessMode === "PAID" ? "تحميل VIP" : "تحميل مجاني"} ${totalExpected > 0 ? "• " + formatBytes(totalExpected) : ""}`;
    statusEl.textContent = "جاري التحميل المباشر بأقصى سرعة للشبكة المحلية...";

    const xhr = new XMLHttpRequest();
    state.activeDownloadXhr = xhr;
    const startMs = Date.now();
    xhr.open("GET", dlUrl, true);
    xhr.responseType = "blob";

    xhr.onprogress = (ev) => {
      const total = ev.total || totalExpected || 0;
      const loaded = ev.loaded || 0;
      const elapsedSec = Math.max(0.2, (Date.now() - startMs) / 1000);
      const speedMb = (loaded / (1024 * 1024)) / elapsedSec;
      const pct = total > 0 ? Math.min(100, Math.round((loaded / total) * 100)) : 50;
      fillEl.style.width = `${pct}%`;
      pctEl.textContent = `${pct}%`;
      sizeEl.textContent = total > 0 ? `${formatBytes(loaded)} / ${formatBytes(total)}` : formatBytes(loaded);
      speedEl.textContent = `${speedMb.toFixed(1)} MB/s`;
    };

    xhr.onload = () => {
      state.activeDownloadXhr = null;
      cancelBtn.classList.add("hidden");
      closeBtn.classList.remove("hidden");
      if (xhr.status >= 200 && xhr.status < 300) {
        fillEl.style.width = "100%";
        pctEl.textContent = "100%";
        statusEl.textContent = "✓ اكتمل التحميل بنجاح وتم حفظ الملف!";
        fbEl.className = "acc-feedback ok";
        fbEl.textContent = fileName;
        fbEl.classList.remove("hidden");
        const blobUrl = URL.createObjectURL(xhr.response);
        const a = document.createElement("a");
        a.href = blobUrl;
        a.download = fileName;
        document.body.appendChild(a);
        a.click();
        a.remove();
        setTimeout(() => URL.revokeObjectURL(blobUrl), 6000);
      } else {
        statusEl.textContent = `تعذر إكمال التحميل (HTTP ${xhr.status})`;
        fbEl.className = "acc-feedback err";
        fbEl.textContent = xhr.status === 403 ? "تم رفض التحميل من الإدارة أو يتطلب اشتراكاً" : "حدث خطأ أثناء التحميل";
        fbEl.classList.remove("hidden");
      }
    };

    xhr.onerror = () => {
      state.activeDownloadXhr = null;
      cancelBtn.classList.add("hidden");
      closeBtn.classList.remove("hidden");
      statusEl.textContent = "انقطع الاتصال أثناء التحميل.";
      fbEl.className = "acc-feedback err";
      fbEl.textContent = "تأكد من اتصالك بشبكة الواي فاي المحلية.";
      fbEl.classList.remove("hidden");
    };

    xhr.onabort = () => {
      state.activeDownloadXhr = null;
      statusEl.textContent = "تم إلغاء التحميل.";
    };

    xhr.send();
  } catch (err) {
    cancelBtn.classList.add("hidden");
    closeBtn.classList.remove("hidden");
    statusEl.textContent = "تعذر الاتصال بخادم الاستراحة للتحقق من التحميل.";
  }
}

function cancelOrCloseDownloadModal() {
  if (state.activeDownloadXhr) {
    try { state.activeDownloadXhr.abort(); } catch (e) {}
    state.activeDownloadXhr = null;
  }
  closeDownloadModalOnly();
}

function closeDownloadModalOnly() {
  document.getElementById("download-modal")?.classList.add("hidden");
}

initLounge();
