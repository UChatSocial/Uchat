(() => {
  "use strict";

  const DEFAULT_MEDIA_API_URL = "https://uchat.verify-uchat.workers.dev";

  // Runtime state held strictly in memory (never written to localStorage/sessionStorage)
  let config = {
    url: sanitizeUrl(window.UCHAT_WEB_CONFIG?.SUPABASE_URL || ""),
    anonKey: (window.UCHAT_WEB_CONFIG?.SUPABASE_ANON_KEY || "").trim(),
    mediaApiUrl: sanitizeUrl(window.UCHAT_WEB_CONFIG?.MEDIA_API_URL || DEFAULT_MEDIA_API_URL)
  };

  let activeSession = null; // { user_id, username, display_name, session_token, session_id }
  let adminApkSession = null; // In-memory admin session for direct APK release uploads
  let latestApkRelease = null;
  let apkUploadInProgress = false;
  let qrState = null;       // { qr_code, poll_secret, pairing_code, expires_at }
  let qrPollTimer = null;
  let qrCountdownTimer = null;
  let realtimeSocket = null;
  let heartbeatTimer = null;
  let fallbackPollTimer = null;
  let refSeq = 1;

  const SERVICE_NOTIFICATION_UID = "uchat_service_notification";
  const APK_STORAGE_PATH = "releases/uchat-latest.apk";

  let conversations = [];
  let activeConversationId = null;
  let messagesByConv = new Map();
  let profilesById = new Map();
  let chatPrefsByConv = new Map();
  let unreadCountsByConv = new Map();
  let lastNotifiedMsgIds = new Set();
  let unreadBaselineReady = false;

  // DOM refs
  const setupScreen = document.getElementById("setup-screen");
  const profilePreviewScreen = document.getElementById("profile-preview-screen");
  const testerInviteScreen = document.getElementById("tester-invite-screen");
  const qrScreen = document.getElementById("qr-screen");
  const workspaceScreen = document.getElementById("workspace-screen");
  const setupForm = document.getElementById("setup-form");
  const cfgUrlInput = document.getElementById("cfg-url");
  const cfgKeyInput = document.getElementById("cfg-key");
  const setupError = document.getElementById("setup-error");
  const pairingCodeEl = document.getElementById("pairing-code");
  const qrHolderEl = document.getElementById("qr-canvas-holder");
  const qrStatusEl = document.getElementById("qr-status");
  const qrCountdownEl = document.getElementById("qr-countdown");
  const qrErrorEl = document.getElementById("qr-error");
  const refreshQrBtn = document.getElementById("refresh-qr-btn");
  const changeServerBtn = document.getElementById("change-server-btn");
  const openAdminApkBtn = document.getElementById("open-admin-apk-btn");
  const qrDownloadApkBtn = document.getElementById("qr-download-apk-btn");
  const qrApkMetaEl = document.getElementById("qr-apk-meta");

  // Profile preview refs
  const profileGoWebBtn = document.getElementById("profile-go-web-btn");
  const profileLoadingEl = document.getElementById("profile-loading");
  const profileContentEl = document.getElementById("profile-content");
  const profileNotFoundEl = document.getElementById("profile-not-found");
  const profileNotFoundTitleEl = document.getElementById("profile-not-found-title");
  const profileNotFoundDescEl = document.getElementById("profile-not-found-desc");
  const profilePreviewAvatarEl = document.getElementById("profile-preview-avatar");
  const profilePreviewNameEl = document.getElementById("profile-preview-name");
  const profilePreviewUsernameEl = document.getElementById("profile-preview-username");
  const profilePreviewAboutEl = document.getElementById("profile-preview-about");
  const profilePreviewJoinedEl = document.getElementById("profile-preview-joined");
  const profileDownloadApkBtn = document.getElementById("profile-download-apk-btn");
  const profileApkMetaEl = document.getElementById("profile-apk-meta");
  const profileOpenAppBtn = document.getElementById("profile-open-app-btn");
  const profileNfDownloadApkBtn = document.getElementById("profile-nf-download-apk-btn");
  const profileNfApkMetaEl = document.getElementById("profile-nf-apk-meta");

  // Exclusive tester invite refs
  const testerLoadingEl = document.getElementById("tester-loading");
  const testerContentEl = document.getElementById("tester-content");
  const testerInvalidEl = document.getElementById("tester-invalid");
  const testerInvalidTitleEl = document.getElementById("tester-invalid-title");
  const testerInvalidDescEl = document.getElementById("tester-invalid-desc");
  const testerStatusChipEl = document.getElementById("tester-status-chip");
  const testerDisplayNameEl = document.getElementById("tester-display-name");
  const testerUsernamePillEl = document.getElementById("tester-username-pill");
  const testerLockNoticeEl = document.getElementById("tester-lock-notice");
  const testerDownloadApkBtn = document.getElementById("tester-download-apk-btn");
  const testerApkMetaEl = document.getElementById("tester-apk-meta");
  let activeTesterInviteToken = "";

  // Workspace refs
  const meAvatarEl = document.getElementById("me-avatar");
  const meNameEl = document.getElementById("me-name");
  const meUsernameEl = document.getElementById("me-username");
  const workspaceAdminApkBtn = document.getElementById("workspace-admin-apk-btn");
  const refreshChatsBtn = document.getElementById("refresh-chats-btn");
  const logoutBtn = document.getElementById("logout-btn");
  const chatSearchInput = document.getElementById("chat-search");
  const convListEl = document.getElementById("conversation-list");
  const emptyChatEl = document.getElementById("empty-chat");
  const activeChatEl = document.getElementById("active-chat");
  const peerAvatarEl = document.getElementById("peer-avatar");
  const peerTitleEl = document.getElementById("peer-title");
  const peerSubtitleEl = document.getElementById("peer-subtitle");
  const messageListEl = document.getElementById("message-list");
  const readonlyBannerEl = document.getElementById("readonly-banner");
  const composerForm = document.getElementById("composer-form");
  const messageInput = document.getElementById("message-input");

  // Admin APK modal refs
  const adminApkModal = document.getElementById("admin-apk-modal");
  const closeAdminApkBtn = document.getElementById("close-admin-apk-btn");
  const adminApkLoginForm = document.getElementById("admin-apk-login-form");
  const adminApkUsernameInput = document.getElementById("admin-apk-username");
  const adminApkPasswordInput = document.getElementById("admin-apk-password");
  const adminApkLoginErrorEl = document.getElementById("admin-apk-login-error");
  const adminApkLoginBtn = document.getElementById("admin-apk-login-btn");
  const adminApkPanel = document.getElementById("admin-apk-panel");
  const adminCurrentUpdatedEl = document.getElementById("admin-current-updated");
  const adminCurrentSummaryEl = document.getElementById("admin-current-summary");
  const adminCopyDirectLinkBtn = document.getElementById("admin-copy-direct-link-btn");
  const adminTestDownloadBtn = document.getElementById("admin-test-download-btn");
  const adminApkUploadForm = document.getElementById("admin-apk-upload-form");
  const adminApkFileInput = document.getElementById("admin-apk-file");
  const adminApkFileInfoEl = document.getElementById("admin-apk-file-info");
  const adminApkVersionInput = document.getElementById("admin-apk-version");
  const adminApkBuildInput = document.getElementById("admin-apk-build");
  const adminApkNotesInput = document.getElementById("admin-apk-notes");
  const adminApkProgressWrap = document.getElementById("admin-apk-progress-wrap");
  const adminApkProgressBar = document.getElementById("admin-apk-progress-bar");
  const adminApkProgressText = document.getElementById("admin-apk-progress-text");
  const adminApkUploadErrorEl = document.getElementById("admin-apk-upload-error");
  const adminApkUploadSuccessEl = document.getElementById("admin-apk-upload-success");
  const adminApkUploadBtn = document.getElementById("admin-apk-upload-btn");

  function sanitizeUrl(raw) {
    const trimmed = String(raw || "").trim().replace(/\/+$/, "");
    if (!trimmed) return "";
    try {
      const parsed = new URL(trimmed);
      if (parsed.protocol === "https:" || parsed.protocol === "http:") {
        return parsed.origin;
      }
    } catch (_) {}
    return "";
  }

  function isSafeMediaUrl(url) {
    if (typeof url !== "string" || !url.trim()) return false;
    const trimmed = url.trim();
    if (trimmed.startsWith("data:image/")) return true;
    try {
      const parsed = new URL(trimmed);
      return parsed.protocol === "https:" || parsed.protocol === "http:";
    } catch (_) {
      return false;
    }
  }

  function normalizeAvatarSrc(raw) {
    if (typeof raw !== "string") return "";
    const trimmed = raw.trim();
    if (!trimmed || trimmed === "__uchat_service_logo__" || trimmed === "uchat://logo") return "";
    if (isSafeMediaUrl(trimmed)) return trimmed;
    // Support legacy raw base64 avatars stored before data-URI normalization
    if (/^[A-Za-z0-9+/=\s]{64,}$/.test(trimmed)) {
      return `data:image/jpeg;base64,${trimmed.replace(/\s+/g, "")}`;
    }
    return "";
  }

  function getPeerUsernameHint(uid, profile, conv) {
    const raw = profile?.username_lower || profile?.username || (conv?.member_usernames || {})[uid] || "";
    return String(raw).trim().replace(/^@+/, "").toLowerCase();
  }

  function getPeerNameHint(uid, profile, conv) {
    const raw = profile?.display_name || (conv?.member_names || {})[uid] || "";
    return String(raw).trim().toLowerCase();
  }

  function isServiceProfile(uid, profile, conv) {
    if (uid === SERVICE_NOTIFICATION_UID) return true;
    if (Boolean(profile?.is_service_account)) return true;
    const uname = getPeerUsernameHint(uid, profile, conv);
    const name = getPeerNameHint(uid, profile, conv);
    return uname === "uchat_service" || uname === "service_notification" || name === "service notification";
  }

  function isAdminProfile(uid, profile, conv) {
    if (Boolean(profile?.is_admin)) return true;
    const uname = getPeerUsernameHint(uid, profile, conv);
    return uname === "uchat";
  }

  function isAffiliateProfile(uid, profile, conv) {
    if (Boolean(profile?.is_affiliate)) return true;
    const uname = getPeerUsernameHint(uid, profile, conv);
    const name = getPeerNameHint(uid, profile, conv);
    return uname === "uchat_affiliate" || uname === "uchataffiliate" || name === "uchat affiliate";
  }

  function hasVerifiedBadge(uid, profile, conv) {
    return isServiceProfile(uid, profile, conv) || isAdminProfile(uid, profile, conv) || isAffiliateProfile(uid, profile, conv);
  }

  function hidesPresenceAndCalls(uid, profile, conv) {
    return isServiceProfile(uid, profile, conv) || isAdminProfile(uid, profile, conv) || isAffiliateProfile(uid, profile, conv);
  }

  function blocksRepliesFromOthers(uid, profile, conv) {
    if (isServiceProfile(uid, profile, conv)) return true;
    if (isAdminProfile(uid, profile, conv) || isAffiliateProfile(uid, profile, conv)) return true;
    return Boolean(profile?.no_one_can_reply);
  }

  function createVerifiedBadgeSvg() {
    const ns = "http://www.w3.org/2000/svg";
    const svg = document.createElementNS(ns, "svg");
    svg.setAttribute("viewBox", "0 0 24 24");
    svg.setAttribute("width", "16");
    svg.setAttribute("height", "16");
    svg.setAttribute("class", "verified-badge");
    svg.setAttribute("aria-label", "Verified account");
    svg.setAttribute("role", "img");
    const circle = document.createElementNS(ns, "path");
    circle.setAttribute("fill", "#1D9BF0");
    circle.setAttribute(
      "d",
      "M22.25 12c0-1.43-.88-2.67-2.19-3.34.46-1.39.2-2.9-.81-3.91s-2.52-1.27-3.91-.81c-.66-1.31-1.91-2.19-3.34-2.19s-2.67.88-3.33 2.19c-1.4-.46-2.91-.2-3.92.81s-1.26 2.52-.8 3.91c-1.31.67-2.2 1.91-2.2 3.34s.89 2.67 2.2 3.34c-.46 1.39-.21 2.9.8 3.91s2.52 1.26 3.91.81c.67 1.31 1.91 2.19 3.34 2.19s2.68-.88 3.34-2.19c1.39.45 2.9.2 3.91-.81s1.27-2.52.81-3.91c1.31-.67 2.19-1.91 2.19-3.34z"
    );
    const check = document.createElementNS(ns, "path");
    check.setAttribute("fill", "#FFFFFF");
    check.setAttribute("d", "M10.54 16.2L6.8 12.46l1.41-1.42 2.33 2.33 5.25-5.25 1.42 1.41-6.67 6.67z");
    svg.appendChild(circle);
    svg.appendChild(check);
    return svg;
  }

  function createUChatLogoSvg() {
    const ns = "http://www.w3.org/2000/svg";
    const svg = document.createElementNS(ns, "svg");
    svg.setAttribute("viewBox", "0 0 48 48");
    svg.setAttribute("width", "24");
    svg.setAttribute("height", "24");
    svg.setAttribute("class", "uchat-logo-svg");
    svg.setAttribute("aria-label", "UChat official logo");
    svg.setAttribute("role", "img");

    const bubble = document.createElementNS(ns, "path");
    bubble.setAttribute("fill", "#25D366");
    bubble.setAttribute(
      "d",
      "M24 5C13.5 5 5 12.9 5 22.6c0 4.2 1.6 8.1 4.3 11.1L7 43l9.7-2.8c2.3.7 4.7 1.1 7.3 1.1 10.5 0 19-7.9 19-17.7C43 12.9 34.5 5 24 5z"
    );

    const uMark = document.createElementNS(ns, "path");
    uMark.setAttribute("fill", "#041A0E");
    uMark.setAttribute(
      "d",
      "M16.5 14.5h4.2v10.2c0 2.5 1.4 3.9 3.3 3.9s3.3-1.4 3.3-3.9V14.5h4.2v10.4c0 4.7-3.1 7.6-7.5 7.6s-7.5-2.9-7.5-7.6V14.5z"
    );

    svg.appendChild(bubble);
    svg.appendChild(uMark);
    return svg;
  }

  function renderNameWithBadge(el, text, verified) {
    el.textContent = "";
    const span = document.createElement("span");
    span.className = "title-text";
    span.textContent = text;
    el.appendChild(span);
    if (verified) {
      el.appendChild(createVerifiedBadgeSvg());
    }
  }

  function renderAvatar(el, { name = "U", avatarUrl = "", isService = false } = {}) {
    el.textContent = "";
    el.classList.toggle("service-avatar", Boolean(isService));
    const initial = String(name || "U").trim().slice(0, 1).toUpperCase() || "U";
    if (isService) {
      el.appendChild(createUChatLogoSvg());
      return;
    }
    const src = normalizeAvatarSrc(avatarUrl);
    if (src) {
      const img = document.createElement("img");
      img.className = "avatar-img";
      img.src = src;
      img.alt = `${name} profile photo`;
      img.onerror = () => {
        el.textContent = initial;
      };
      el.appendChild(img);
    } else {
      el.textContent = initial;
    }
  }

  function detectBrowserInfo() {
    const ua = navigator.userAgent || "";
    let browser = "Web Browser";
    if (ua.includes("Edg/")) browser = "Microsoft Edge";
    else if (ua.includes("Chrome/")) browser = "Google Chrome";
    else if (ua.includes("Firefox/")) browser = "Mozilla Firefox";
    else if (ua.includes("Safari/")) browser = "Safari";

    let platform = "Desktop";
    if (/Windows/i.test(ua)) platform = "Windows";
    else if (/Macintosh|Mac OS/i.test(ua)) platform = "macOS";
    else if (/Linux/i.test(ua)) platform = "Linux";
    else if (/Android/i.test(ua)) platform = "Android Web";
    else if (/iPhone|iPad/i.test(ua)) platform = "iOS Web";

    return { deviceName: `${browser} on ${platform}`, platform };
  }

  // IndexedDB local-first cache for conversations & messages on web
  function openLocalDb() {
    return new Promise((resolve, reject) => {
      if (!window.indexedDB) {
        resolve(null);
        return;
      }
      const req = indexedDB.open("uchat_web_cache_v1", 1);
      req.onupgradeneeded = () => {
        const db = req.result;
        if (!db.objectStoreNames.contains("conversations")) {
          db.createObjectStore("conversations", { keyPath: "id" });
        }
        if (!db.objectStoreNames.contains("messages")) {
          const store = db.createObjectStore("messages", { keyPath: "id" });
          store.createIndex("by_conv", "conversation_id", { unique: false });
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => reject(req.error);
    });
  }

  async function cachePutAll(storeName, items) {
    try {
      const db = await openLocalDb();
      if (!db || !items.length) return;
      const tx = db.transaction(storeName, "readwrite");
      const store = tx.objectStore(storeName);
      items.forEach((item) => store.put(item));
    } catch (_) {}
  }

  async function cacheClearAll() {
    try {
      const db = await openLocalDb();
      if (!db) return;
      await new Promise((resolve) => {
        const tx = db.transaction(["conversations", "messages"], "readwrite");
        tx.objectStore("conversations").clear();
        tx.objectStore("messages").clear();
        tx.oncomplete = () => resolve();
        tx.onerror = () => resolve();
      });
    } catch (_) {}
  }

  async function cachePruneStaleConversations(validIdsSet) {
    try {
      const db = await openLocalDb();
      if (!db) return;
      await new Promise((resolve) => {
        const tx = db.transaction(["conversations", "messages"], "readwrite");
        const convStore = tx.objectStore("conversations");
        const msgStore = tx.objectStore("messages");
        const convReq = convStore.getAllKeys();
        convReq.onsuccess = () => {
          const keys = convReq.result || [];
          keys.forEach((cid) => {
            if (!validIdsSet.has(cid)) {
              convStore.delete(cid);
              const idx = msgStore.index("by_conv");
              const mReq = idx.getAllKeys(IDBKeyRange.only(cid));
              mReq.onsuccess = () => {
                (mReq.result || []).forEach((mid) => msgStore.delete(mid));
              };
            }
          });
        };
        tx.oncomplete = () => resolve();
        tx.onerror = () => resolve();
      });
    } catch (_) {}
  }

  async function cacheDeleteMessagesByIds(ids) {
    if (!ids.length) return;
    try {
      const db = await openLocalDb();
      if (!db) return;
      const tx = db.transaction("messages", "readwrite");
      const store = tx.objectStore("messages");
      ids.forEach((id) => store.delete(id));
    } catch (_) {}
  }

  async function cacheLoadConversations() {
    try {
      const db = await openLocalDb();
      if (!db) return [];
      return await new Promise((resolve) => {
        const tx = db.transaction("conversations", "readonly");
        const req = tx.objectStore("conversations").getAll();
        req.onsuccess = () => resolve(req.result || []);
        req.onerror = () => resolve([]);
      });
    } catch (_) {
      return [];
    }
  }

  async function cacheLoadMessages(convId) {
    try {
      const db = await openLocalDb();
      if (!db) return [];
      return await new Promise((resolve) => {
        const tx = db.transaction("messages", "readonly");
        const idx = tx.objectStore("messages").index("by_conv");
        const req = idx.getAll(IDBKeyRange.only(convId));
        req.onsuccess = () => {
          const rows = (req.result || []).filter(
            (m) => !m.deleted && m.text !== "This message was deleted"
          );
          rows.sort((a, b) => new Date(a.created_at) - new Date(b.created_at));
          resolve(rows);
        };
        req.onerror = () => resolve([]);
      });
    } catch (_) {
      return [];
    }
  }

  async function purgeAllChatMediaViaStorageApi() {
    if (!config.url || !config.anonKey) return;

    // 1. Purge temporary chat media on Cloudflare R2 (preserves avatars/, channels/, channel_posts/, releases/)
    if (config.mediaApiUrl && activeSession?.session_token) {
      try {
        await fetch(`${config.mediaApiUrl}/purge-chat-media`, {
          method: "POST",
          headers: {
            "x-uchat-token": activeSession.session_token
          }
        });
      } catch (_) {}
    }

    // 2. Also purge any legacy temporary chat media still in Supabase Storage
    const paths = new Set();
    try {
      const listed = await rpc("uchat_list_chat_media_paths", {}, true);
      if (Array.isArray(listed)) {
        listed.forEach((p) => {
          const clean = String(p || "").trim().replace(/^\/+/, "");
          const low = clean.toLowerCase();
          if (
            clean &&
            !low.includes("/avatars/") &&
            !low.startsWith("avatars/") &&
            !low.includes("/channels/") &&
            !low.includes("/channel_posts/") &&
            !low.includes("/releases/") &&
            !low.startsWith("releases/")
          ) {
            paths.add(clean);
          }
        });
      }
    } catch (_) {}

    const allPaths = Array.from(paths);
    if (!allPaths.length) return;
    const headers = {
      apikey: config.anonKey,
      Authorization: `Bearer ${config.anonKey}`,
      "Content-Type": "application/json"
    };
    if (activeSession?.session_token) {
      headers["x-uchat-token"] = activeSession.session_token;
    }
    for (let i = 0; i < allPaths.length; i += 100) {
      const chunk = allPaths.slice(i, i + 100);
      try {
        await fetch(`${config.url}/storage/v1/object/uchat-media`, {
          method: "DELETE",
          headers,
          body: JSON.stringify({ prefixes: chunk })
        });
      } catch (_) {}
    }
  }

  async function ensureWebGlobalPurge() {
    const flagKey = "uchat_web_global_purge_v5";
    let alreadyPurged = false;
    try {
      alreadyPurged = window.localStorage.getItem(flagKey) === "1";
    } catch (_) {}
    if (alreadyPurged) return;

    conversations = [];
    activeConversationId = null;
    messagesByConv.clear();
    chatPrefsByConv.clear();
    unreadCountsByConv.clear();
    await cacheClearAll();
    try {
      await purgeAllChatMediaViaStorageApi();
    } catch (_) {}
    try {
      await rpc("uchat_admin_delete_all_conversations", {}, true);
    } catch (_) {}
    await cacheClearAll();
    emptyChatEl.classList.remove("hidden");
    activeChatEl.classList.add("hidden");
    renderConversations();
    try {
      window.localStorage.setItem(flagKey, "1");
    } catch (_) {}
  }

  async function rpc(fnName, body = {}, useSession = false, tokenOverride = "") {
    const headers = {
      apikey: config.anonKey,
      Authorization: `Bearer ${config.anonKey}`,
      "Content-Type": "application/json",
      Accept: "application/json"
    };
    const token = tokenOverride || (useSession ? activeSession?.session_token : "");
    if (token) {
      headers["x-uchat-token"] = token;
    }
    const resp = await fetch(`${config.url}/rest/v1/rpc/${encodeURIComponent(fnName)}`, {
      method: "POST",
      headers,
      body: JSON.stringify(body)
    });
    const text = await resp.text();
    const data = text ? JSON.parse(text) : null;
    if (!resp.ok) {
      throw new Error(data?.message || data?.details || `Request failed (${resp.status})`);
    }
    return data;
  }

  async function rest(path, options = {}) {
    if (!activeSession?.session_token) throw new Error("Not signed in");
    const headers = {
      apikey: config.anonKey,
      Authorization: `Bearer ${config.anonKey}`,
      "x-uchat-token": activeSession.session_token,
      Accept: "application/json",
      ...(options.headers || {})
    };
    const resp = await fetch(`${config.url}/rest/v1/${path}`, {
      ...options,
      headers
    });
    const text = await resp.text();
    const data = text ? JSON.parse(text) : null;
    if (!resp.ok) {
      if (resp.status === 401 || resp.status === 403) {
        handleSessionRevoked();
      }
      throw new Error(data?.message || `HTTP ${resp.status}`);
    }
    return data;
  }

  function showScreen(name) {
    setupScreen.classList.toggle("hidden", name !== "setup");
    profilePreviewScreen.classList.toggle("hidden", name !== "profile");
    if (testerInviteScreen) testerInviteScreen.classList.toggle("hidden", name !== "tester");
    qrScreen.classList.toggle("hidden", name !== "qr");
    workspaceScreen.classList.toggle("hidden", name !== "workspace");
  }

  function formatFileSize(bytes) {
    const n = Number(bytes || 0);
    if (!Number.isFinite(n) || n <= 0) return "";
    if (n >= 1024 * 1024) return `${(n / (1024 * 1024)).toFixed(1)} MB`;
    if (n >= 1024) return `${Math.round(n / 1024)} KB`;
    return `${n} B`;
  }

  function formatJoinDate(iso) {
    if (!iso) return "";
    try {
      const d = new Date(iso);
      if (Number.isNaN(d.getTime())) return "";
      return d.toLocaleDateString("en-US", {
        year: "numeric",
        month: "long",
        day: "numeric"
      });
    } catch (_) {
      return "";
    }
  }

  function formatReleaseTimestamp(iso) {
    if (!iso) return "";
    try {
      const d = new Date(iso);
      if (Number.isNaN(d.getTime())) return "";
      return d.toLocaleString("en-US", {
        month: "short",
        day: "numeric",
        year: "numeric",
        hour: "2-digit",
        minute: "2-digit"
      });
    } catch (_) {
      return "";
    }
  }

  function buildApkDownloadUrl(release) {
    const rawUrl = String(release?.download_url || "").trim();
    if (!rawUrl || !isSafeMediaUrl(rawUrl) || rawUrl.startsWith("data:")) return "";
    // Cloudflare R2 objects already send Content-Disposition: attachment; only append ?download= for legacy Supabase URLs
    if (!rawUrl.includes("/storage/v1/object/")) {
      return rawUrl;
    }
    try {
      const parsed = new URL(rawUrl);
      const safeFile = String(release?.file_name || "uchat-latest.apk")
        .trim()
        .replace(/[^A-Za-z0-9._-]/g, "_") || "uchat-latest.apk";
      if (!parsed.searchParams.has("download")) {
        parsed.searchParams.set("download", safeFile);
      }
      return parsed.toString();
    } catch (_) {
      return rawUrl;
    }
  }

  function configureDownloadButton(anchorEl, release, defaultLabel) {
    if (!anchorEl) return;
    const dlUrl = buildApkDownloadUrl(release);
    if (dlUrl) {
      const fileName = String(release?.file_name || "uchat-latest.apk").trim() || "uchat-latest.apk";
      anchorEl.href = dlUrl;
      anchorEl.setAttribute("download", fileName);
      anchorEl.classList.remove("is-disabled");
      anchorEl.removeAttribute("aria-disabled");
    } else {
      anchorEl.href = "#";
      anchorEl.removeAttribute("download");
      anchorEl.classList.add("is-disabled");
      anchorEl.setAttribute("aria-disabled", "true");
    }
    if (defaultLabel) {
      const span = anchorEl.querySelector("span");
      if (span) span.textContent = defaultLabel;
    }
  }

  function applyLatestApkToButtons(release) {
    latestApkRelease = release || null;
    const hasApk = Boolean(buildApkDownloadUrl(latestApkRelease));
    const version = String(latestApkRelease?.version_name || "").trim();
    const buildNo = Number(latestApkRelease?.build_number || 0);
    const sizeText = formatFileSize(latestApkRelease?.file_size_bytes);
    const parts = [];
    if (version) parts.push(`v${version}`);
    if (buildNo > 0) parts.push(`Build ${buildNo}`);
    if (sizeText) parts.push(sizeText);
    parts.push("Android APK");
    const metaSummary = hasApk
      ? parts.join(" • ")
      : "Latest Android APK will appear here once uploaded by admin.";

    configureDownloadButton(profileDownloadApkBtn, latestApkRelease, "Download UChat");
    configureDownloadButton(profileNfDownloadApkBtn, latestApkRelease, "Download UChat");
    configureDownloadButton(qrDownloadApkBtn, latestApkRelease);

    if (profileApkMetaEl) profileApkMetaEl.textContent = metaSummary;
    if (profileNfApkMetaEl) profileNfApkMetaEl.textContent = metaSummary;
    if (qrApkMetaEl) qrApkMetaEl.textContent = metaSummary;

    if (adminCurrentSummaryEl && adminCurrentUpdatedEl && adminTestDownloadBtn) {
      if (hasApk) {
        const fileName = latestApkRelease.file_name || "uchat-latest.apk";
        const notes = String(latestApkRelease.release_notes || "").trim();
        adminCurrentSummaryEl.textContent = notes
          ? `${fileName} — ${parts.join(" • ")} (${notes})`
          : `${fileName} — ${parts.join(" • ")}`;
        const updatedLabel = formatReleaseTimestamp(latestApkRelease.updated_at);
        adminCurrentUpdatedEl.textContent = updatedLabel ? `Updated ${updatedLabel}` : "Live";
        configureDownloadButton(adminTestDownloadBtn, latestApkRelease);
        adminTestDownloadBtn.classList.remove("hidden");
        if (adminApkVersionInput && !adminApkVersionInput.value.trim() && version) {
          adminApkVersionInput.value = version;
        }
        if (adminApkBuildInput && buildNo > 0 && Number(adminApkBuildInput.value || 0) <= buildNo) {
          adminApkBuildInput.value = String(buildNo + 1);
        }
      } else {
        adminCurrentSummaryEl.textContent = "No APK uploaded yet. Upload your first signed APK below.";
        adminCurrentUpdatedEl.textContent = "Not uploaded";
        adminTestDownloadBtn.classList.add("hidden");
      }
    }
  }

  async function loadLatestApkRelease() {
    if (!config.url || !config.anonKey) {
      applyLatestApkToButtons(null);
      return null;
    }
    try {
      const release = await rpc("uchat_get_latest_apk_release", {}, false);
      applyLatestApkToButtons(release);
      return release;
    } catch (_) {
      applyLatestApkToButtons(null);
      return null;
    }
  }

  function parseAppRoute() {
    const pathname = (window.location.pathname || "/").replace(/\/+$/, "") || "/";
    const params = new URLSearchParams(window.location.search || "");

    // /u/<username> or /profile/<username>
    const profilePathMatch = pathname.match(/^\/(?:u|profile)\/([^/?#]+)$/i);
    if (profilePathMatch && profilePathMatch[1]) {
      let decoded = profilePathMatch[1];
      try { decoded = decodeURIComponent(decoded); } catch (_) {}
      const clean = decoded.trim().replace(/^@+/, "");
      if (clean) return { type: "profile", username: clean };
    }

    const queryUser = (params.get("u") || params.get("username") || "").trim().replace(/^@+/, "");
    if (queryUser) return { type: "profile", username: queryUser };

    // /test/<invite_token> or ?test=<invite_token>
    const testerPathMatch = pathname.match(/^\/test\/([^/?#]+)$/i);
    if (testerPathMatch && testerPathMatch[1]) {
      let decoded = testerPathMatch[1];
      try { decoded = decodeURIComponent(decoded); } catch (_) {}
      const cleanToken = decoded.trim().replace(/[^a-zA-Z0-9_-]/g, "");
      if (cleanToken) return { type: "tester-invite", token: cleanToken };
    }
    const queryTestToken = (params.get("test") || "").trim().replace(/[^a-zA-Z0-9_-]/g, "");
    if (queryTestToken) return { type: "tester-invite", token: queryTestToken };

    // /download-apk or ?download=apk
    if (/^\/download-apk$/i.test(pathname) || (params.get("download") || "").toLowerCase() === "apk") {
      return { type: "download-apk" };
    }

    // /admin-apk or ?admin=apk
    if (/^\/admin-apk$/i.test(pathname) || (params.get("admin") || "").toLowerCase() === "apk") {
      return { type: "admin-apk" };
    }

    return { type: "web" };
  }

  function isSafeHttpDownloadUrl(rawUrl) {
    const clean = String(rawUrl || "").trim();
    if (!clean) return false;
    try {
      const parsed = new URL(clean);
      return parsed.protocol === "https:" || parsed.protocol === "http:";
    } catch (_) {
      return false;
    }
  }

  async function openTesterInvite(rawToken) {
    clearQrTimers();
    const token = String(rawToken || "").trim().replace(/[^a-zA-Z0-9_-]/g, "");
    activeTesterInviteToken = token;
    showScreen("tester");
    if (testerLoadingEl) testerLoadingEl.classList.remove("hidden");
    if (testerContentEl) testerContentEl.classList.add("hidden");
    if (testerInvalidEl) testerInvalidEl.classList.add("hidden");
    document.title = "Exclusive Early Tester Invite — UChat";

    let invite = null;
    try {
      invite = await rpc("uchat_get_tester_invite", { p_token: token }, false);
    } catch (_) {
      invite = null;
    }

    if (testerLoadingEl) testerLoadingEl.classList.add("hidden");

    if (!invite || !invite.username) {
      if (testerInvalidTitleEl) testerInvalidTitleEl.textContent = "Invite Link Not Found";
      if (testerInvalidDescEl) {
        testerInvalidDescEl.textContent =
          "This exclusive tester link is invalid or has been removed by the UChat admin.";
      }
      if (testerInvalidEl) testerInvalidEl.classList.remove("hidden");
      return;
    }

    if (invite.is_revoked) {
      if (testerInvalidTitleEl) testerInvalidTitleEl.textContent = "Tester Access Revoked";
      if (testerInvalidDescEl) {
        testerInvalidDescEl.textContent =
          `Early tester access for @${String(invite.username)} has been revoked by the admin.`;
      }
      if (testerInvalidEl) testerInvalidEl.classList.remove("hidden");
      return;
    }

    const handle = String(invite.username || "").trim().replace(/^@+/, "");
    const displayName = String(invite.display_name || handle || "Exclusive Tester").trim();
    const isClaimed = Boolean(invite.is_claimed);
    const rawApkUrl = String(invite.apk_download_url || "").trim();
    const safeApkUrl = isSafeHttpDownloadUrl(rawApkUrl) ? rawApkUrl : "";
    const version = String(invite.apk_version || "").trim();

    if (testerDisplayNameEl) testerDisplayNameEl.textContent = displayName;
    if (testerUsernamePillEl) testerUsernamePillEl.textContent = `@${handle}`;
    document.title = `@${handle} — UChat Exclusive Tester`;

    let expiryNote = "Auto-deletes after 7 days";
    if (invite.expires_at) {
      const expMs = Date.parse(String(invite.expires_at));
      if (!Number.isNaN(expMs)) {
        const remMs = Math.max(0, expMs - Date.now());
        const daysLeft = Math.ceil(remMs / 86400000);
        expiryNote = daysLeft <= 1 ? "Expires in <1 day" : `Expires in ${daysLeft} days`;
      }
    }

    if (testerStatusChipEl) {
      testerStatusChipEl.textContent = isClaimed
        ? `Locked to Registered Device • ${expiryNote}`
        : `Active Invite • ${expiryNote}`;
    }
    if (testerLockNoticeEl) {
      testerLockNoticeEl.textContent = isClaimed
        ? "This Test ID is locked to its registered phone and cannot be used on another device or in the main UChat app. Profile editing and Linked Devices are disabled. This test account will be automatically suspended and deleted from the server after 7 days (Admin can also delete it anytime)."
        : "This Exclusive Tester APK has Sign-Up, profile editing, and Linked Devices disabled. Your Test ID works only in this tester APK (not the main UChat app), locks permanently to your phone on first login, and will be automatically suspended and deleted after 7 days (Admin can also delete it anytime).";
    }

    if (testerDownloadApkBtn) {
      if (safeApkUrl) {
        testerDownloadApkBtn.href = safeApkUrl;
        testerDownloadApkBtn.setAttribute("download", `uchat-tester-${handle}.apk`);
        testerDownloadApkBtn.classList.remove("is-disabled");
        testerDownloadApkBtn.removeAttribute("aria-disabled");
      } else {
        testerDownloadApkBtn.href = "#";
        testerDownloadApkBtn.removeAttribute("download");
        testerDownloadApkBtn.classList.add("is-disabled");
        testerDownloadApkBtn.setAttribute("aria-disabled", "true");
      }
    }

    if (testerApkMetaEl) {
      testerApkMetaEl.textContent = safeApkUrl
        ? (version ? `${version} • Android Tester APK` : "Exclusive Android Tester APK")
        : "Admin has not configured the Exclusive Tester APK link yet. Ask admin to set it in Admin Panel → Generate Test IDs.";
    }

    if (testerContentEl) testerContentEl.classList.remove("hidden");
  }

  async function openProfilePreview(rawUsername) {
    clearQrTimers();
    const cleanUsername = String(rawUsername || "").trim().replace(/^@+/, "");
    showScreen("profile");
    profileLoadingEl.classList.remove("hidden");
    profileContentEl.classList.add("hidden");
    profileNotFoundEl.classList.add("hidden");
    document.title = cleanUsername ? `@${cleanUsername} — UChat` : "Profile Preview — UChat";

    const [profileResult] = await Promise.allSettled([
      rpc("uchat_public_profile_preview", { p_username: cleanUsername }, false),
      loadLatestApkRelease()
    ]);

    const profile = profileResult.status === "fulfilled" ? profileResult.value : null;
    profileLoadingEl.classList.add("hidden");

    if (!profile || !profile.username) {
      profileNotFoundTitleEl.textContent = cleanUsername ? `@${cleanUsername} not found` : "Profile not found";
      profileNotFoundDescEl.textContent =
        "This UChat profile link may be incorrect or the account is unavailable. You can still download UChat for Android below.";
      profileNotFoundEl.classList.remove("hidden");
      document.title = "Profile Not Found — UChat";
      return;
    }

    const displayName = String(profile.display_name || profile.username || "UChat User").trim();
    const handle = String(profile.username || cleanUsername).trim().replace(/^@+/, "");
    const handleLower = String(profile.username_lower || handle).trim().toLowerCase();
    const isService = Boolean(profile.is_service_account);
    const verified = Boolean(profile.is_admin || profile.is_affiliate || isService);

    renderAvatar(profilePreviewAvatarEl, {
      name: displayName,
      avatarUrl: profile.avatar_url || "",
      isService
    });
    renderNameWithBadge(profilePreviewNameEl, displayName, verified);
    profilePreviewUsernameEl.textContent = `@${handle}`;

    const aboutText = String(profile.about || "").trim();
    if (aboutText) {
      profilePreviewAboutEl.textContent = aboutText;
      profilePreviewAboutEl.classList.remove("hidden");
    } else {
      profilePreviewAboutEl.textContent = "";
      profilePreviewAboutEl.classList.add("hidden");
    }

    const joinedStr = formatJoinDate(profile.joined_at);
    profilePreviewJoinedEl.textContent = joinedStr ? `Joined ${joinedStr}` : "Joined UChat";

    profileOpenAppBtn.href = `uchat://u/${encodeURIComponent(handleLower)}`;
    document.title = `${displayName} (@${handle}) — UChat`;
    profileContentEl.classList.remove("hidden");
  }

  function getActiveAdminToken() {
    if (activeSession?.session_token) {
      const me = profilesById.get(activeSession.user_id);
      if (isAdminProfile(activeSession.user_id, me || { username: activeSession.username }, null)) {
        return activeSession.session_token;
      }
    }
    return adminApkSession?.session_token || "";
  }

  function resetAdminUploadFeedback() {
    adminApkUploadErrorEl.classList.add("hidden");
    adminApkUploadErrorEl.textContent = "";
    adminApkUploadSuccessEl.classList.add("hidden");
    adminApkUploadSuccessEl.textContent = "";
    adminApkProgressWrap.classList.add("hidden");
    adminApkProgressBar.style.width = "0%";
    adminApkProgressText.textContent = "Uploading 0%...";
  }

  async function openAdminApkModal() {
    if (!config.url || !config.anonKey) {
      showScreen("setup");
      return;
    }
    adminApkLoginErrorEl.classList.add("hidden");
    resetAdminUploadFeedback();
    adminApkModal.classList.remove("hidden");

    const hasToken = Boolean(getActiveAdminToken());
    adminApkLoginForm.classList.toggle("hidden", hasToken);
    adminApkPanel.classList.toggle("hidden", !hasToken);

    await loadLatestApkRelease();
    if (!hasToken && adminApkUsernameInput) {
      adminApkUsernameInput.focus();
    }
  }

  function closeAdminApkModal() {
    if (apkUploadInProgress) return;
    adminApkModal.classList.add("hidden");
  }

  function uploadApkBinaryToStorage(file, token, onProgress) {
    return new Promise((resolve, reject) => {
      const xhr = new XMLHttpRequest();
      const useR2 = Boolean(config.mediaApiUrl);
      const uploadEndpoint = useR2
        ? `${config.mediaApiUrl}/upload/${APK_STORAGE_PATH}`
        : `${config.url}/storage/v1/object/uchat-media/${APK_STORAGE_PATH}`;
      xhr.open(useR2 ? "PUT" : "POST", uploadEndpoint, true);

      if (useR2) {
        const safeFileName = String(file.name || "uchat-latest.apk").replace(/[^A-Za-z0-9._-]/g, "_");
        xhr.setRequestHeader("x-uchat-token", token);
        xhr.setRequestHeader("x-file-name", safeFileName);
      } else {
        xhr.setRequestHeader("apikey", config.anonKey);
        xhr.setRequestHeader("Authorization", `Bearer ${config.anonKey}`);
        xhr.setRequestHeader("x-uchat-token", token);
        xhr.setRequestHeader("x-upsert", "true");
        xhr.setRequestHeader("cache-control", "60");
      }
      xhr.setRequestHeader("Content-Type", "application/vnd.android.package-archive");

      xhr.upload.onprogress = (evt) => {
        if (evt.lengthComputable && typeof onProgress === "function") {
          onProgress(evt.loaded, evt.total);
        }
      };

      xhr.onload = () => {
        if (xhr.status >= 200 && xhr.status < 300) {
          let uploadedUrl = "";
          if (useR2) {
            try {
              const parsed = JSON.parse(xhr.responseText || "{}");
              uploadedUrl = String(parsed.url || "").trim();
            } catch (_) {}
          }
          resolve(uploadedUrl);
        } else {
          let errMsg = `Storage upload failed (${xhr.status})`;
          try {
            const parsed = JSON.parse(xhr.responseText || "{}");
            errMsg = parsed.message || parsed.error || errMsg;
          } catch (_) {}
          reject(new Error(errMsg));
        }
      };

      xhr.onerror = () => {
        reject(new Error("Network error while uploading APK. Check your connection and R2 Worker settings."));
      };

      xhr.send(file);
    });
  }

  function clearQrTimers() {
    if (qrPollTimer) clearInterval(qrPollTimer);
    if (qrCountdownTimer) clearInterval(qrCountdownTimer);
    qrPollTimer = null;
    qrCountdownTimer = null;
  }

  function renderQrSvg(payload) {
    qrHolderEl.textContent = "";
    if (typeof window.qrcode !== "function") {
      qrHolderEl.textContent = "QR library unavailable — use pairing code";
      return;
    }
    const qr = window.qrcode(0, "M");
    qr.addData(payload);
    qr.make();
    const parser = new DOMParser();
    const svgDoc = parser.parseFromString(qr.createSvgTag({ cellSize: 6, margin: 2 }), "image/svg+xml");
    const svgEl = svgDoc.documentElement;
    qrHolderEl.appendChild(document.importNode(svgEl, true));
  }

  let cachedWebGeo = null;

  function countryFromCode(raw) {
    const clean = String(raw || "").trim();
    if (clean.length === 2 && /^[A-Za-z]{2}$/.test(clean) && typeof Intl !== "undefined" && Intl.DisplayNames) {
      try {
        const full = new Intl.DisplayNames(["en"], { type: "region" }).of(clean.toUpperCase());
        if (full) return full;
      } catch (_) {}
    }
    return clean;
  }

  function joinLocParts(city, region, country) {
    const seen = new Set();
    const out = [];
    [city, region, countryFromCode(country)].forEach((p) => {
      const clean = String(p || "").trim();
      if (clean && !seen.has(clean.toLowerCase())) {
        seen.add(clean.toLowerCase());
        out.push(clean);
      }
    });
    return out.length ? out.join(", ").slice(0, 120) : "";
  }

  async function fetchJsonWithTimeout(url, timeoutMs = 2800) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), timeoutMs);
    try {
      const resp = await fetch(url, { signal: ctrl.signal, headers: { Accept: "application/json" } });
      clearTimeout(timer);
      if (!resp.ok) return null;
      return await resp.json();
    } catch (_) {
      clearTimeout(timer);
      return null;
    }
  }

  async function resolveBrowserGpsLocationIfGranted() {
    try {
      if (!navigator.geolocation || !navigator.permissions) return "";
      const perm = await navigator.permissions.query({ name: "geolocation" });
      if (perm.state !== "granted") return "";
      const pos = await new Promise((resolve) => {
        navigator.geolocation.getCurrentPosition(
          (p) => resolve(p),
          () => resolve(null),
          { enableHighAccuracy: false, timeout: 1800, maximumAge: 600000 }
        );
      });
      if (!pos?.coords) return "";
      const lat = encodeURIComponent(pos.coords.latitude.toFixed(5));
      const lon = encodeURIComponent(pos.coords.longitude.toFixed(5));
      const geo = await fetchJsonWithTimeout(
        `https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=${lat}&longitude=${lon}&localityLanguage=en`,
        2200
      );
      if (!geo) return "";
      return joinLocParts(geo.city || geo.locality, geo.principalSubdivision, geo.countryName || geo.countryCode);
    } catch (_) {
      return "";
    }
  }

  async function collectWebLoginContext() {
    const now = new Date();
    const loginDate = now.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" });
    const loginTime = now.toLocaleTimeString("en-US", { hour: "2-digit", minute: "2-digit", hour12: true });
    if (cachedWebGeo && cachedWebGeo.ip !== "Unavailable" && cachedWebGeo.location !== "Unavailable") {
      return { ...cachedWebGeo, loginDate, loginTime };
    }
    let ip = "Unavailable";
    let location = (await resolveBrowserGpsLocationIfGranted()) || "Unavailable";

    // Fixed trusted GeoIP providers ordered by ISP accuracy
    const ipinfo = await fetchJsonWithTimeout("https://ipinfo.io/json");
    if (ipinfo) {
      if (ipinfo.ip) ip = String(ipinfo.ip).slice(0, 64);
      if (location === "Unavailable") {
        const loc = joinLocParts(ipinfo.city, ipinfo.region, ipinfo.country);
        if (loc) location = loc;
      }
    }

    if (ip === "Unavailable" || location === "Unavailable") {
      const ipapi = await fetchJsonWithTimeout("https://ipapi.co/json/");
      if (ipapi && !ipapi.error) {
        if (ip === "Unavailable" && ipapi.ip) ip = String(ipapi.ip).slice(0, 64);
        if (location === "Unavailable") {
          const loc = joinLocParts(ipapi.city, ipapi.region, ipapi.country_name || ipapi.country);
          if (loc) location = loc;
        }
      }
    }

    if (ip === "Unavailable" || location === "Unavailable") {
      const geojs = await fetchJsonWithTimeout("https://get.geojs.io/v1/ip/geo.json");
      if (geojs) {
        if (ip === "Unavailable" && geojs.ip) ip = String(geojs.ip).slice(0, 64);
        if (location === "Unavailable") {
          const loc = joinLocParts(geojs.city, geojs.region, geojs.country);
          if (loc) location = loc;
        }
      }
    }

    if (ip === "Unavailable" || location === "Unavailable") {
      const ipwho = await fetchJsonWithTimeout("https://ipwho.is/");
      if (ipwho && ipwho.success !== false) {
        if (ip === "Unavailable" && ipwho.ip) ip = String(ipwho.ip).slice(0, 64);
        if (location === "Unavailable") {
          const loc = joinLocParts(ipwho.city, ipwho.region, ipwho.country);
          if (loc) location = loc;
        }
      }
    }

    cachedWebGeo = { ip, location };
    return { ip, location, loginDate, loginTime };
  }

  async function startQrSession() {
    clearQrTimers();
    qrErrorEl.classList.add("hidden");
    qrStatusEl.textContent = "Generating QR...";
    pairingCodeEl.textContent = "---- ----";
    showScreen("qr");

    try {
      const info = detectBrowserInfo();
      const webCtx = await collectWebLoginContext().catch(() => ({ ip: "Unavailable", location: "Unavailable" }));
      let created;
      try {
        created = await rpc("uchat_web_create_qr", {
          p_device_name: info.deviceName,
          p_platform: info.platform,
          p_ip_address: webCtx.ip || "",
          p_location: webCtx.location || ""
        });
      } catch (createErr) {
        if (/could not find the function|p_ip_address/i.test(createErr.message || "")) {
          created = await rpc("uchat_web_create_qr", {
            p_device_name: info.deviceName,
            p_platform: info.platform
          });
        } else {
          throw createErr;
        }
      }
      qrState = created;
      pairingCodeEl.textContent = created.pairing_code || "---- ----";
      const qrUri = `uchat://link?code=${encodeURIComponent(created.qr_code)}&device=${encodeURIComponent(info.deviceName)}&platform=${encodeURIComponent(info.platform)}`;
      renderQrSvg(qrUri);
      qrStatusEl.textContent = "Scan with UChat Android";

      const expiresAtMs = new Date(created.expires_at).getTime();
      const updateCountdown = () => {
        const leftSec = Math.max(0, Math.ceil((expiresAtMs - Date.now()) / 1000));
        qrCountdownEl.textContent = leftSec > 0 ? `Expires in ${leftSec}s` : "Expired";
        if (leftSec === 0) {
          startQrSession();
        }
      };
      updateCountdown();
      qrCountdownTimer = setInterval(updateCountdown, 1000);

      qrPollTimer = setInterval(async () => {
        if (!qrState) return;
        try {
          const webCtx = await collectWebLoginContext();
          let claimed;
          try {
            claimed = await rpc("uchat_web_claim_qr", {
              p_qr_code: qrState.qr_code,
              p_poll_secret: qrState.poll_secret,
              p_ip_address: webCtx.ip,
              p_location: webCtx.location,
              p_login_date: webCtx.loginDate,
              p_login_time: webCtx.loginTime
            });
          } catch (claimErr) {
            if (/could not find the function|p_ip_address/i.test(claimErr.message || "")) {
              claimed = await rpc("uchat_web_claim_qr", {
                p_qr_code: qrState.qr_code,
                p_poll_secret: qrState.poll_secret
              });
            } else {
              throw claimErr;
            }
          }
          if (claimed?.status === "approved" && claimed.session_token) {
            clearQrTimers();
            activeSession = claimed;
            enterWorkspace();
          } else if (claimed?.status === "expired") {
            startQrSession();
          }
        } catch (err) {
          qrErrorEl.textContent = err.message;
          qrErrorEl.classList.remove("hidden");
        }
      }, 2000);
    } catch (err) {
      qrStatusEl.textContent = "Connection error";
      qrErrorEl.textContent = `${err.message}. Make sure you ran the latest supabase_schema.sql in Supabase SQL Editor.`;
      qrErrorEl.classList.remove("hidden");
    }
  }

  function disconnectRealtime() {
    if (heartbeatTimer) clearInterval(heartbeatTimer);
    if (fallbackPollTimer) clearInterval(fallbackPollTimer);
    heartbeatTimer = null;
    fallbackPollTimer = null;
    if (realtimeSocket) {
      try { realtimeSocket.close(1000, "logout"); } catch (_) {}
      realtimeSocket = null;
    }
  }

  function connectRealtime() {
    disconnectRealtime();
    const wsBase = config.url.replace(/^https:\/\//, "wss://").replace(/^http:\/\//, "ws://");
    const wsUrl = `${wsBase}/realtime/v1/websocket?apikey=${encodeURIComponent(config.anonKey)}&vsn=1.0.0`;
    const ws = new WebSocket(wsUrl);
    realtimeSocket = ws;

    ws.onopen = () => {
      ws.send(JSON.stringify({
        topic: "realtime:uchat-sync",
        event: "phx_join",
        payload: {
          config: {
            broadcast: { self: false, ack: false },
            presence: { key: "" },
            postgres_changes: [{ event: "*", schema: "public" }]
          },
          access_token: config.anonKey
        },
        ref: String(refSeq++)
      }));
    };

    ws.onmessage = (evt) => {
      try {
        const msg = JSON.parse(evt.data);
        if (msg.event === "broadcast" || msg.event === "postgres_changes") {
          const tbl = msg.payload?.data?.table || msg.payload?.payload?.table || "";
          if (tbl && !["messages", "conversations", "chat_prefs", "history_sync_batches"].includes(tbl)) {
            return;
          }
          if (tbl === "history_sync_batches" || !tbl) pullPhoneHistorySync();
          refreshConversations();
          if (activeConversationId && (tbl === "messages" || !tbl)) {
            refreshMessages(activeConversationId);
          }
        }
      } catch (_) {}
    };

    heartbeatTimer = setInterval(() => {
      if (ws.readyState === WebSocket.OPEN) {
        ws.send(JSON.stringify({
          topic: "phoenix",
          event: "heartbeat",
          payload: {},
          ref: String(refSeq++)
        }));
      }
    }, 25000);

    fallbackPollTimer = setInterval(async () => {
      if (!activeSession || document.hidden) return;
      try {
        const uid = await rpc("uchat_validate_session", {}, true);
        if (!uid) {
          handleSessionRevoked();
          return;
        }
        pullPhoneHistorySync();
        refreshConversations();
        if (activeConversationId) refreshMessages(activeConversationId);
      } catch (_) {}
    }, 30000);
  }

  function handleSessionRevoked() {
    disconnectRealtime();
    activeSession = null;
    activeConversationId = null;
    conversations = [];
    messagesByConv.clear();
    profilesById.clear();
    chatPrefsByConv.clear();
    unreadCountsByConv.clear();
    lastNotifiedMsgIds.clear();
    unreadBaselineReady = false;
    document.title = "UChat Web";
    startQrSession();
  }

  function getDirectPeerId(conv) {
    if (!conv || conv.kind === "group") return null;
    const uid = activeSession?.user_id;
    const members = Array.isArray(conv.member_uids) ? conv.member_uids : [];
    if (members.length === 1 && members[0] === uid) return uid;
    return members.find((m) => m !== uid) || null;
  }

  function isSelfConv(conv) {
    const uid = activeSession?.user_id;
    const members = Array.isArray(conv?.member_uids) ? conv.member_uids : [];
    return conv?.kind === "direct" && members.length === 1 && members[0] === uid;
  }

  function convTitle(conv) {
    if (conv.kind === "group") return conv.title || "Group Chat";
    const uid = activeSession?.user_id;
    if (isSelfConv(conv)) return "Saved Messages (You)";
    const peer = getDirectPeerId(conv);
    if (!peer) return conv.title || "Conversation";
    if (peer === SERVICE_NOTIFICATION_UID) return "Service Notification";
    const profile = profilesById.get(peer);
    if (profile?.display_name) return profile.display_name;
    const names = conv.member_names || {};
    const usernames = conv.member_usernames || {};
    return names[peer] || (profile?.username ? `@${profile.username}` : (usernames[peer] ? `@${usernames[peer]}` : "UChat User"));
  }

  function convPeerHandle(conv) {
    const peer = getDirectPeerId(conv);
    if (!peer || peer === SERVICE_NOTIFICATION_UID) return "";
    const profile = profilesById.get(peer);
    const uname = profile?.username || (conv.member_usernames || {})[peer] || "";
    return uname ? `@${uname.replace(/^@+/, "")}` : "";
  }

  function convAvatarMeta(conv) {
    const title = convTitle(conv);
    if (conv.kind === "group") {
      return { name: title, avatarUrl: conv.avatar_url || "", isService: false };
    }
    const uid = activeSession?.user_id;
    if (isSelfConv(conv)) {
      const me = profilesById.get(uid);
      return { name: title, avatarUrl: me?.avatar_url || activeSession?.avatar_url || "", isService: false };
    }
    const peer = getDirectPeerId(conv);
    const profile = peer ? profilesById.get(peer) : null;
    if (isServiceProfile(peer, profile, conv)) {
      return { name: "Service Notification", avatarUrl: "", isService: true };
    }
    const allowPhoto = profile ? profile.show_profile_photo !== false : true;
    return {
      name: title,
      avatarUrl: allowPhoto ? (profile?.avatar_url || "") : "",
      isService: false
    };
  }

  function updateMeHeader() {
    if (!activeSession) return;
    const me = profilesById.get(activeSession.user_id);
    const displayName = me?.display_name || activeSession.display_name || activeSession.username || "UChat User";
    const username = me?.username || activeSession.username || "";
    const avatarUrl = me?.avatar_url || activeSession.avatar_url || "";
    renderAvatar(meAvatarEl, { name: displayName, avatarUrl, isService: false });
    meNameEl.classList.add("title-with-badge");
    const meVerified = hasVerifiedBadge(activeSession.user_id, me || { username }, null);
    renderNameWithBadge(meNameEl, displayName, meVerified);
    meUsernameEl.textContent = username ? `@${username.replace(/^@+/, "")}` : "";
    if (workspaceAdminApkBtn) {
      const isMeAdmin = isAdminProfile(activeSession.user_id, me || { username }, null);
      workspaceAdminApkBtn.classList.toggle("hidden", !isMeAdmin);
    }
  }

  function updateActiveChatHeader() {
    if (!activeConversationId) return;
    const conv = conversations.find((c) => c.id === activeConversationId);
    if (!conv) return;
    const title = convTitle(conv);
    const peerUid = getDirectPeerId(conv);
    const peerProfile = peerUid ? profilesById.get(peerUid) : null;
    const isSelf = isSelfConv(conv);
    const isService = !isSelf && conv.kind === "direct" && isServiceProfile(peerUid, peerProfile, conv);
    const isOfficial = !isSelf && !isService && conv.kind === "direct" &&
      (isAffiliateProfile(peerUid, peerProfile, conv) || isAdminProfile(peerUid, peerProfile, conv));
    const verified = !isSelf && conv.kind === "direct" && hasVerifiedBadge(peerUid, peerProfile, conv);

    renderAvatar(peerAvatarEl, convAvatarMeta(conv));
    renderNameWithBadge(peerTitleEl, title, verified);

    if (conv.kind === "group") {
      peerSubtitleEl.textContent = `${(conv.member_uids || []).length} members`;
    } else if (isService) {
      peerSubtitleEl.textContent = "Official UChat notification";
    } else if (isOfficial) {
      peerSubtitleEl.textContent = convPeerHandle(conv);
    } else if (isSelf) {
      peerSubtitleEl.textContent = "Message yourself • Synced across devices";
    } else if (peerProfile && !hidesPresenceAndCalls(peerUid, peerProfile, conv)) {
      if (peerProfile.online && peerProfile.show_online !== false) {
        peerSubtitleEl.textContent = "Online";
      } else if (peerProfile.show_last_seen !== false && peerProfile.last_seen) {
        const dt = new Date(peerProfile.last_seen);
        peerSubtitleEl.textContent = `Offline • Last seen ${dt.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })}`;
      } else {
        peerSubtitleEl.textContent = "Offline";
      }
    } else {
      peerSubtitleEl.textContent = convPeerHandle(conv) || "UChat";
    }

    const readOnly = !isSelf && conv.kind === "direct" && blocksRepliesFromOthers(peerUid, peerProfile, conv);
    if (readOnly) {
      composerForm.classList.add("hidden");
      messageInput.disabled = true;
      messageInput.value = "";
      readonlyBannerEl.classList.remove("hidden");
      readonlyBannerEl.textContent = isService
        ? "Official UChat notification — replies are disabled"
        : "Replies are disabled for this official account";
    } else {
      readonlyBannerEl.classList.add("hidden");
      messageInput.disabled = false;
      composerForm.classList.remove("hidden");
    }
  }

  let lastProfileBatchFetchMs = 0;

  async function refreshProfilesForConversations() {
    if (!activeSession) return;
    const idSet = new Set();
    if (activeSession.user_id) idSet.add(activeSession.user_id);
    conversations.forEach((c) => {
      if (Array.isArray(c.member_uids)) {
        c.member_uids.forEach((id) => {
          if (id && /^[a-zA-Z0-9_-]{3,128}$/.test(id)) idSet.add(id);
        });
      }
    });
    const allIds = Array.from(idSet).slice(0, 200);
    if (!allIds.length) return;
    const now = Date.now();
    const missingIds = allIds.filter((id) => !profilesById.has(id));
    // Only re-fetch all profiles at most once per 90s; otherwise fetch only newly seen member IDs
    const ids = (now - lastProfileBatchFetchMs >= 90000) ? allIds : missingIds;
    if (!ids.length) return;
    if (ids.length === allIds.length) lastProfileBatchFetchMs = now;
    try {
      for (let i = 0; i < ids.length; i += 40) {
        const batch = ids.slice(i, i + 40);
        const inClause = `in.(${batch.map((id) => encodeURIComponent(id)).join(",")})`;
        const rows = await rest(`profiles?select=*&id=${inClause}`);
        if (Array.isArray(rows)) {
          rows.forEach((p) => {
            if (p?.id) profilesById.set(p.id, p);
          });
        }
      }
      // Fallback: ensure own profile is always loaded even if batch failed
      if (activeSession.user_id && !profilesById.has(activeSession.user_id)) {
        const meRows = await rest(`profiles?select=*&id=eq.${encodeURIComponent(activeSession.user_id)}&limit=1`);
        if (Array.isArray(meRows) && meRows[0]?.id) {
          profilesById.set(meRows[0].id, meRows[0]);
        }
      }
      updateMeHeader();
      renderConversations();
      updateActiveChatHeader();
      if (activeConversationId) renderMessages(activeConversationId);
    } catch (_) {}
  }

  function updateDocumentUnreadTitle() {
    let total = 0;
    unreadCountsByConv.forEach((cnt) => {
      if (cnt > 0) total += cnt;
    });
    document.title = total > 0 ? `(${total > 99 ? "99+" : total}) UChat Web` : "UChat Web";
  }

  function isPrivateViewMessage(msg) {
    if (!msg) return false;
    const msgType = String(msg.message_type || "").trim().toLowerCase();
    const mediaName = String(msg.media_name || "").trim().toLowerCase();
    const text = typeof msg.text === "string" ? msg.text.trim() : "";
    return (
      msgType === "private_image" ||
      mediaName === "private_view" ||
      mediaName === "opened" ||
      /^\[private_image\]$/i.test(text)
    );
  }

  function isPrivateViewOpened(msg) {
    if (!msg) return false;
    const msgType = String(msg.message_type || "").trim().toLowerCase();
    const mediaName = String(msg.media_name || "").trim().toLowerCase();
    const text = typeof msg.text === "string" ? msg.text.trim() : "";
    if (mediaName === "opened") return true;
    if (/^opened(\s+private\s+photo)?$/i.test(text)) return true;
    if (msgType === "private_image" && !msg.media_url && mediaName !== "" && mediaName !== "private_view") {
      return true;
    }
    return false;
  }

  function maybeShowWebNotification(msg, conv) {
    if (!("Notification" in window) || Notification.permission !== "granted") return;
    if (!document.hidden && msg.conversation_id === activeConversationId) return;
    const senderProfile = profilesById.get(msg.sender_id);
    const title = conv ? convTitle(conv) : (senderProfile?.display_name || msg.sender_name || "UChat");
    const isPvNotif = isPrivateViewMessage(msg);
    const body = isPvNotif
      ? (isPrivateViewOpened(msg) ? "Opened" : "Access Private view photos from UChat app")
      : (msg.text || (msg.message_type && msg.message_type !== "text" ? `[${msg.message_type}]` : "New message"));
    try {
      const notif = new Notification(title, {
        body: body.slice(0, 140),
        tag: `uchat_conv_${msg.conversation_id}`
      });
      notif.onclick = () => {
        window.focus();
        if (msg.conversation_id) selectConversation(msg.conversation_id);
        notif.close();
      };
    } catch (_) {}
  }

  async function refreshUnreadCounts() {
    if (!activeSession) return;
    const uid = activeSession.user_id;
    try {
      const [prefRows, recentIncoming] = await Promise.all([
        rest(`chat_prefs?owner_id=eq.${encodeURIComponent(uid)}`).catch(() => []),
        rest(
          `messages?select=id,conversation_id,sender_id,sender_name,text,message_type,media_name,media_url,read_by,deleted,created_at&member_uids=${encodeURIComponent(`cs.{"${uid}"}`)}&sender_id=neq.${encodeURIComponent(uid)}&read_by=${encodeURIComponent(`not.cs.{"${uid}"}`)}&deleted=eq.false&order=created_at.desc&limit=50`
        ).catch(() => [])
      ]);

      chatPrefsByConv.clear();
      if (Array.isArray(prefRows)) {
        prefRows.forEach((p) => {
          if (p?.conversation_id) chatPrefsByConv.set(p.conversation_id, p);
        });
      }

      const computedCounts = new Map();
      const convById = new Map(conversations.map((c) => [c.id, c]));

      if (Array.isArray(recentIncoming)) {
        // Process oldest-to-newest for notifications
        const chronological = recentIncoming.slice().reverse();
        chronological.forEach((m) => {
          if (!m?.id || !m.conversation_id) return;
          const readBy = Array.isArray(m.read_by) ? m.read_by : [];
          const isReadByMe = readBy.includes(uid);
          const pref = chatPrefsByConv.get(m.conversation_id);
          const prefUpdatedMs = pref?.updated_at ? new Date(pref.updated_at).getTime() : 0;
          const msgMs = m.created_at ? new Date(m.created_at).getTime() : 0;
          const markedReadAfterMsg = pref && Number(pref.unread_count || 0) === 0 && prefUpdatedMs > 0 && msgMs <= prefUpdatedMs;

          if (!isReadByMe && !markedReadAfterMsg && m.conversation_id !== activeConversationId) {
            computedCounts.set(m.conversation_id, (computedCounts.get(m.conversation_id) || 0) + 1);
            if (unreadBaselineReady && !lastNotifiedMsgIds.has(m.id)) {
              maybeShowWebNotification(m, convById.get(m.conversation_id));
            }
          }
          lastNotifiedMsgIds.add(m.id);
        });
        if (lastNotifiedMsgIds.size > 400) {
          const keep = Array.from(lastNotifiedMsgIds).slice(-250);
          lastNotifiedMsgIds = new Set(keep);
        }
        unreadBaselineReady = true;
      }

      unreadCountsByConv.clear();
      conversations.forEach((c) => {
        if (c.id === activeConversationId) {
          unreadCountsByConv.set(c.id, 0);
          return;
        }
        const prefCount = Number(chatPrefsByConv.get(c.id)?.unread_count || 0);
        const computed = computedCounts.get(c.id) || 0;
        unreadCountsByConv.set(c.id, Math.max(prefCount, computed));
      });

      updateDocumentUnreadTitle();
      renderConversations();
    } catch (_) {}
  }

  async function markConversationReadOnWeb(convId) {
    if (!activeSession || !convId) return;
    const uid = activeSession.user_id;
    unreadCountsByConv.set(convId, 0);
    const nowIso = new Date().toISOString();
    const existingPref = chatPrefsByConv.get(convId) || {};
    chatPrefsByConv.set(convId, { ...existingPref, conversation_id: convId, unread_count: 0, updated_at: nowIso });
    updateDocumentUnreadTitle();
    renderConversations();

    try {
      await rest("chat_prefs?on_conflict=owner_id,conversation_id", {
        method: "POST",
        headers: { "Content-Type": "application/json", Prefer: "resolution=merge-duplicates" },
        body: JSON.stringify({
          owner_id: uid,
          conversation_id: convId,
          unread_count: 0,
          hidden: false,
          updated_at: nowIso
        })
      });
    } catch (_) {}

    // Also mark unread messages in this conversation as read_by me
    try {
      const list = messagesByConv.get(convId) || [];
      const unreadMsgs = list.filter((m) => m.sender_id !== uid && !(Array.isArray(m.read_by) && m.read_by.includes(uid))).slice(-20);
      for (const m of unreadMsgs) {
        const nextRead = Array.from(new Set([...(Array.isArray(m.read_by) ? m.read_by : []), uid]));
        const nextDelivered = Array.from(new Set([...(Array.isArray(m.delivered_to) ? m.delivered_to : []), uid]));
        m.read_by = nextRead;
        m.delivered_to = nextDelivered;
        await rest(`messages?id=eq.${encodeURIComponent(m.id)}&conversation_id=eq.${encodeURIComponent(convId)}`, {
          method: "PATCH",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ read_by: nextRead, delivered_to: nextDelivered, updated_at: nowIso })
        }).catch(() => {});
      }
    } catch (_) {}
  }

  function formatConvTime(isoStr) {
    if (!isoStr) return "";
    const dt = new Date(isoStr);
    if (Number.isNaN(dt.getTime())) return "";
    const now = new Date();
    const sameDay = dt.toDateString() === now.toDateString();
    return sameDay
      ? dt.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" })
      : dt.toLocaleDateString([], { day: "2-digit", month: "short" });
  }

  function renderConversations() {
    const q = (chatSearchInput.value || "").trim().toLowerCase();
    convListEl.textContent = "";
    const filtered = conversations.filter((c) => {
      const t = convTitle(c).toLowerCase();
      return !q || t.includes(q) || (c.last_message_text || "").toLowerCase().includes(q);
    });

    filtered.forEach((conv) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = `conv-item${conv.id === activeConversationId ? " active" : ""}`;
      btn.addEventListener("click", () => selectConversation(conv.id));

      const title = convTitle(conv);
      const peerUid = getDirectPeerId(conv);
      const peerProfile = peerUid ? profilesById.get(peerUid) : null;
      const verified = !isSelfConv(conv) && conv.kind === "direct" && hasVerifiedBadge(peerUid, peerProfile, conv);
      const unread = conv.id === activeConversationId ? 0 : (unreadCountsByConv.get(conv.id) || 0);

      const av = document.createElement("div");
      av.className = "avatar";
      renderAvatar(av, convAvatarMeta(conv));

      const body = document.createElement("div");
      body.className = "conv-body";

      const topRow = document.createElement("div");
      topRow.className = "conv-top-row";

      const tEl = document.createElement("div");
      tEl.className = "conv-title";
      renderNameWithBadge(tEl, title, verified);

      const timeEl = document.createElement("span");
      timeEl.className = `conv-time${unread > 0 ? " unread" : ""}`;
      timeEl.textContent = formatConvTime(conv.last_message_at);

      topRow.appendChild(tEl);
      topRow.appendChild(timeEl);

      const bottomRow = document.createElement("div");
      bottomRow.className = "conv-bottom-row";

      const pEl = document.createElement("div");
      pEl.className = `conv-preview${unread > 0 ? " unread" : ""}`;
      const lastType = String(conv.last_message_type || "").trim().toLowerCase();
      const lastText = typeof conv.last_message_text === "string" ? conv.last_message_text.trim() : "";
      if (lastType === "private_image" || /^\[private_image\]$/i.test(lastText)) {
        const cachedList = messagesByConv.get(conv.id) || [];
        const latestMsg = cachedList.length ? cachedList[cachedList.length - 1] : null;
        const openedPrev =
          (latestMsg && isPrivateViewMessage(latestMsg) && isPrivateViewOpened(latestMsg)) ||
          /\bopened\b/i.test(lastText);
        pEl.textContent = openedPrev ? "Opened" : "Access Private view photos from UChat app";
      } else {
        pEl.textContent = conv.last_message_text ||
          (isServiceProfile(peerUid, peerProfile, conv) ? "Official UChat notification" : "No messages yet");
      }
      bottomRow.appendChild(pEl);

      if (unread > 0) {
        const badge = document.createElement("span");
        badge.className = "unread-badge";
        badge.textContent = unread > 99 ? "99+" : String(unread);
        badge.setAttribute("aria-label", `${unread} unread messages`);
        bottomRow.appendChild(badge);
      }

      body.appendChild(topRow);
      body.appendChild(bottomRow);
      btn.appendChild(av);
      btn.appendChild(body);
      convListEl.appendChild(btn);
    });
  }

  function renderMessages(convId) {
    const list = (messagesByConv.get(convId) || []).filter(
      (msg) => !msg.deleted && msg.text !== "This message was deleted"
    );
    messageListEl.textContent = "";
    const uid = activeSession?.user_id;

    list.forEach((msg) => {
      const row = document.createElement("div");
      const mine = msg.sender_id === uid;
      row.className = `msg-row${mine ? " mine" : ""}`;

      const bubble = document.createElement("div");
      bubble.className = "msg-bubble";

      if (!mine && msg.sender_name) {
        const sender = document.createElement("div");
        sender.className = "msg-sender title-with-badge";
        const senderProfile = profilesById.get(msg.sender_id);
        const activeConv = conversations.find((c) => c.id === convId);
        const senderLabel = senderProfile?.display_name || msg.sender_name;
        renderNameWithBadge(sender, senderLabel, hasVerifiedBadge(msg.sender_id, senderProfile, activeConv));
        bubble.appendChild(sender);
      }

      const isPrivateViewMsg = isPrivateViewMessage(msg);

      if (isPrivateViewMsg) {
        const isOpened = isPrivateViewOpened(msg);
        const pvBox = document.createElement("div");
        pvBox.style.display = "flex";
        pvBox.style.alignItems = "center";
        pvBox.style.gap = "10px";
        pvBox.style.padding = "8px 12px";
        pvBox.style.borderRadius = "10px";
        pvBox.style.background = isOpened ? "rgba(255,255,255,0.05)" : "rgba(37,211,102,0.14)";
        pvBox.style.border = isOpened ? "1px solid rgba(255,255,255,0.14)" : "1px solid rgba(37,211,102,0.42)";

        const badge = document.createElement("span");
        badge.style.display = "inline-flex";
        badge.style.alignItems = "center";
        badge.style.justifyContent = "center";
        badge.style.width = "28px";
        badge.style.height = "28px";
        badge.style.borderRadius = "50%";
        badge.style.fontWeight = "800";
        badge.style.fontSize = "13px";
        badge.style.flexShrink = "0";
        if (isOpened) {
          badge.style.border = "2px dashed rgba(255,255,255,0.42)";
          badge.style.color = "rgba(255,255,255,0.5)";
          badge.textContent = "";
        } else {
          badge.style.background = "#25D366";
          badge.style.color = "#0B141A";
          badge.textContent = "P";
        }

        const pvCopy = document.createElement("div");
        const pvTitle = document.createElement("div");
        pvTitle.style.fontWeight = "600";
        pvTitle.style.fontSize = "14px";
        pvTitle.textContent = isOpened ? "Opened" : "Access Private view photos from UChat app";
        if (isOpened) {
          pvTitle.style.fontStyle = "italic";
          pvTitle.style.opacity = "0.78";
        }
        pvCopy.appendChild(pvTitle);

        if (!isOpened) {
          const pvSub = document.createElement("div");
          pvSub.style.fontSize = "12px";
          pvSub.style.opacity = "0.82";
          pvSub.textContent = "Protected view-once photo — disabled on web to prevent screenshots.";
          pvCopy.appendChild(pvSub);
        }

        pvBox.appendChild(badge);
        pvBox.appendChild(pvCopy);
        bubble.appendChild(pvBox);
      } else if (msg.message_type === "image" && isSafeMediaUrl(msg.media_url)) {
        const img = document.createElement("img");
        img.className = "msg-img";
        img.src = msg.media_url;
        img.alt = "Shared photo";
        bubble.appendChild(img);
      }

      if (!isPrivateViewMsg) {
        const bodyText = document.createElement("div");
        bodyText.style.whiteSpace = "pre-wrap";
        bodyText.textContent = msg.text || (msg.message_type !== "text" ? `[${msg.message_type}]` : "");
        bubble.appendChild(bodyText);
      }

      const timeEl = document.createElement("div");
      timeEl.className = "msg-time";
      const dt = msg.created_at ? new Date(msg.created_at) : null;
      timeEl.textContent = dt ? dt.toLocaleTimeString([], { hour: "2-digit", minute: "2-digit" }) : "";
      bubble.appendChild(timeEl);

      row.appendChild(bubble);
      messageListEl.appendChild(row);
    });
    messageListEl.scrollTop = messageListEl.scrollHeight;
  }

  async function refreshConversations() {
    if (!activeSession) return;
    const uid = activeSession.user_id;
    const rows = await rest(
      `conversations?member_uids=${encodeURIComponent(`cs.{"${uid}"}`)}&order=last_message_at.desc`
    );
    if (Array.isArray(rows)) {
      const validIds = new Set(rows.map((c) => c.id));
      conversations = rows;
      Array.from(messagesByConv.keys()).forEach((cid) => {
        if (!validIds.has(cid)) messagesByConv.delete(cid);
      });
      await cachePruneStaleConversations(validIds);
      if (rows.length) {
        await cachePutAll("conversations", rows);
      }
      if (activeConversationId && !validIds.has(activeConversationId)) {
        activeConversationId = null;
        activeChatEl.classList.add("hidden");
        emptyChatEl.classList.remove("hidden");
      }
      renderConversations();
      updateActiveChatHeader();
      refreshProfilesForConversations();
      refreshUnreadCounts();
    }
  }

  async function refreshMessages(convId) {
    if (!activeSession || !convId) return;
    const uid = activeSession.user_id;
    const rows = await rest(
      `messages?conversation_id=${encodeURIComponent(`eq.${convId}`)}&member_uids=${encodeURIComponent(`cs.{"${uid}"}`)}&order=created_at.desc&limit=100`
    );
    if (Array.isArray(rows)) {
      const ordered = rows.reverse();
      const deletedIds = ordered
        .filter((m) => m.deleted || m.text === "This message was deleted")
        .map((m) => m.id)
        .filter(Boolean);
      const visibleRemote = ordered.filter(
        (m) => !m.deleted && m.text !== "This message was deleted"
      );
      if (deletedIds.length) {
        await cacheDeleteMessagesByIds(deletedIds);
      }
      const deletedSet = new Set(deletedIds);
      const existing = (messagesByConv.get(convId) || []).filter(
        (m) => !m.deleted && m.text !== "This message was deleted" && !deletedSet.has(m.id)
      );
      const mergedMap = new Map();
      existing.forEach((m) => mergedMap.set(m.id, m));
      visibleRemote.forEach((m) => mergedMap.set(m.id, m));
      const merged = Array.from(mergedMap.values()).sort(
        (a, b) => new Date(a.created_at) - new Date(b.created_at)
      );
      messagesByConv.set(convId, merged);
      if (visibleRemote.length) {
        await cachePutAll("messages", visibleRemote);
      }
      if (activeConversationId === convId) {
        renderMessages(convId);
        markConversationReadOnWeb(convId);
      }
    }
  }

  async function selectConversation(convId) {
    if ("Notification" in window && Notification.permission === "default") {
      Notification.requestPermission().catch(() => {});
    }
    activeConversationId = convId;
    const conv = conversations.find((c) => c.id === convId);
    if (!conv) return;
    emptyChatEl.classList.add("hidden");
    activeChatEl.classList.remove("hidden");

    updateActiveChatHeader();
    renderConversations();

    const cached = await cacheLoadMessages(convId);
    if (cached.length && !messagesByConv.has(convId)) {
      messagesByConv.set(convId, cached);
    }
    renderMessages(convId);
    await refreshMessages(convId);
    markConversationReadOnWeb(convId);
  }

  async function pullPhoneHistorySync() {
    if (!activeSession) return;
    try {
      const batches = await rpc("uchat_pull_history_sync_batches", {}, true);
      if (!Array.isArray(batches) || batches.length === 0) return;

      const syncedConvs = [];
      const syncedMsgs = [];
      const ackIds = [];

      batches.forEach((b) => {
        if (b?.id) ackIds.push(b.id);
        const convs = Array.isArray(b?.payload?.conversations) ? b.payload.conversations : [];
        const msgs = Array.isArray(b?.payload?.messages) ? b.payload.messages : [];
        syncedConvs.push(...convs);
        syncedMsgs.push(...msgs);
      });

      if (syncedConvs.length) {
        await cachePutAll("conversations", syncedConvs);
        const convMap = new Map();
        conversations.forEach((c) => convMap.set(c.id, c));
        syncedConvs.forEach((c) => {
          if (!convMap.has(c.id)) convMap.set(c.id, c);
        });
        conversations = Array.from(convMap.values()).sort(
          (a, b) => new Date(b.last_message_at) - new Date(a.last_message_at)
        );
        renderConversations();
      }

      if (syncedMsgs.length) {
        await cachePutAll("messages", syncedMsgs);
        const byConv = new Map();
        syncedMsgs.forEach((m) => {
          if (!m?.conversation_id) return;
          if (!byConv.has(m.conversation_id)) byConv.set(m.conversation_id, []);
          byConv.get(m.conversation_id).push(m);
        });
        byConv.forEach((incoming, convId) => {
          const existing = messagesByConv.get(convId) || [];
          const mergedMap = new Map();
          existing.forEach((m) => mergedMap.set(m.id, m));
          incoming.forEach((m) => mergedMap.set(m.id, m));
          const merged = Array.from(mergedMap.values()).sort(
            (a, b) => new Date(a.created_at) - new Date(b.created_at)
          );
          messagesByConv.set(convId, merged);
        });
        if (activeConversationId) renderMessages(activeConversationId);
      }

      if (ackIds.length) {
        await rpc("uchat_ack_history_sync_batches", { p_batch_ids: ackIds }, true);
      }
    } catch (_) {}
  }

  async function enterWorkspace() {
    showScreen("workspace");
    updateMeHeader();

    await ensureWebGlobalPurge();
    const cachedConvs = await cacheLoadConversations();
    if (cachedConvs.length) {
      conversations = cachedConvs.sort((a, b) => new Date(b.last_message_at) - new Date(a.last_message_at));
      renderConversations();
    }
    await pullPhoneHistorySync();
    await refreshConversations();
    await refreshProfilesForConversations();
    connectRealtime();
  }

  composerForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const text = messageInput.value.trim();
    if (!text || !activeConversationId || !activeSession) return;
    const conv = conversations.find((c) => c.id === activeConversationId);
    if (!conv) return;
    const peerUid = getDirectPeerId(conv);
    const peerProfile = peerUid ? profilesById.get(peerUid) : null;
    if (!isSelfConv(conv) && conv.kind === "direct" && blocksRepliesFromOthers(peerUid, peerProfile, conv)) {
      updateActiveChatHeader();
      return;
    }
    messageInput.value = "";

    const nowIso = new Date().toISOString();
    const payload = {
      conversation_id: conv.id,
      sender_id: activeSession.user_id,
      sender_name: activeSession.display_name || activeSession.username || "UChat User",
      member_uids: conv.member_uids || [activeSession.user_id],
      message_type: "text",
      text: text.slice(0, 4000),
      delivered_to: [activeSession.user_id],
      read_by: [activeSession.user_id],
      created_at: nowIso,
      updated_at: nowIso
    };

    try {
      await rest("messages", {
        method: "POST",
        headers: { "Content-Type": "application/json", Prefer: "return=representation" },
        body: JSON.stringify(payload)
      });
      await rest(`conversations?id=${encodeURIComponent(`eq.${conv.id}`)}`, {
        method: "PATCH",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          last_message_text: text.slice(0, 140),
          last_message_type: "text",
          last_message_sender_id: activeSession.user_id,
          last_message_at: nowIso,
          updated_at: nowIso
        })
      });
      if (realtimeSocket && realtimeSocket.readyState === WebSocket.OPEN) {
        ["messages", "conversations"].forEach((tbl) => {
          realtimeSocket.send(JSON.stringify({
            topic: "realtime:uchat-sync",
            event: "broadcast",
            payload: { type: "broadcast", event: "table_changed", payload: { table: tbl } },
            ref: String(refSeq++)
          }));
        });
      }
      await refreshMessages(conv.id);
      await refreshConversations();
    } catch (err) {
      alert(err.message || "Failed to send message");
    }
  });

  async function bootFromRoute() {
    const route = parseAppRoute();
    if (route.type === "tester-invite") {
      await openTesterInvite(route.token);
      return;
    }

    if (route.type === "profile") {
      await openProfilePreview(route.username);
      return;
    }

    if (route.type === "download-apk") {
      startQrSession();
      const release = await loadLatestApkRelease();
      const dlUrl = buildApkDownloadUrl(release);
      if (dlUrl) {
        window.location.href = dlUrl;
      } else {
        qrErrorEl.textContent = "No Android APK has been uploaded yet. Please check back shortly.";
        qrErrorEl.classList.remove("hidden");
      }
      return;
    }

    startQrSession();
    loadLatestApkRelease();
    if (route.type === "admin-apk") {
      openAdminApkModal();
    }
  }

  setupForm.addEventListener("submit", (e) => {
    e.preventDefault();
    setupError.classList.add("hidden");
    const cleanUrl = sanitizeUrl(cfgUrlInput.value);
    const cleanKey = cfgKeyInput.value.trim();
    if (!cleanUrl || cleanKey.length < 20) {
      setupError.textContent = "Please enter a valid Supabase Project URL and public Anon Key.";
      setupError.classList.remove("hidden");
      return;
    }
    config = {
      url: cleanUrl,
      anonKey: cleanKey,
      mediaApiUrl: config.mediaApiUrl || DEFAULT_MEDIA_API_URL
    };
    bootFromRoute();
  });

  [profileDownloadApkBtn, profileNfDownloadApkBtn, qrDownloadApkBtn, adminTestDownloadBtn].forEach((btn) => {
    if (!btn) return;
    btn.addEventListener("click", (e) => {
      if (btn.classList.contains("is-disabled") || !buildApkDownloadUrl(latestApkRelease)) {
        e.preventDefault();
        const msg = "Latest Android APK has not been uploaded by admin yet.";
        if (btn === profileDownloadApkBtn && profileApkMetaEl) profileApkMetaEl.textContent = msg;
        if (btn === profileNfDownloadApkBtn && profileNfApkMetaEl) profileNfApkMetaEl.textContent = msg;
        if (btn === qrDownloadApkBtn && qrApkMetaEl) qrApkMetaEl.textContent = msg;
      }
    });
  });

  if (testerDownloadApkBtn) {
    testerDownloadApkBtn.addEventListener("click", (e) => {
      if (testerDownloadApkBtn.classList.contains("is-disabled") || !isSafeHttpDownloadUrl(testerDownloadApkBtn.href)) {
        e.preventDefault();
        if (testerApkMetaEl) {
          testerApkMetaEl.textContent = "Exclusive Tester APK link is not set yet. Ask the admin to set it in Admin Panel → Generate Test IDs.";
        }
        return;
      }
      if (activeTesterInviteToken) {
        rpc("uchat_mark_tester_invite_downloaded", { p_token: activeTesterInviteToken }, false).catch(() => {});
      }
    });
  }

  if (profileGoWebBtn) {
    profileGoWebBtn.addEventListener("click", () => {
      try {
        window.history.replaceState({}, "", "/");
      } catch (_) {}
      document.title = "UChat — Private Messaging & Calls";
      startQrSession();
      loadLatestApkRelease();
    });
  }

  if (openAdminApkBtn) {
    openAdminApkBtn.addEventListener("click", openAdminApkModal);
  }
  if (workspaceAdminApkBtn) {
    workspaceAdminApkBtn.addEventListener("click", openAdminApkModal);
  }
  if (closeAdminApkBtn) {
    closeAdminApkBtn.addEventListener("click", closeAdminApkModal);
  }
  if (adminApkModal) {
    adminApkModal.addEventListener("click", (e) => {
      if (e.target === adminApkModal) closeAdminApkModal();
    });
  }

  if (adminApkLoginForm) {
    adminApkLoginForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      adminApkLoginErrorEl.classList.add("hidden");
      const username = adminApkUsernameInput.value.trim().replace(/^@+/, "");
      const password = adminApkPasswordInput.value;
      if (!username || !password) {
        adminApkLoginErrorEl.textContent = "Please enter your admin username and password.";
        adminApkLoginErrorEl.classList.remove("hidden");
        return;
      }

      adminApkLoginBtn.disabled = true;
      adminApkLoginBtn.textContent = "Verifying...";
      try {
        const signedIn = await rpc("uchat_signin", {
          p_username: username,
          p_password: password
        }, false);
        if (!signedIn?.session_token) {
          throw new Error("Sign in failed. Please try again.");
        }

        const profileCheck = await rpc("uchat_public_profile_preview", {
          p_username: signedIn.username || username
        }, false);
        if (!profileCheck?.is_admin) {
          try {
            await rpc("uchat_signout", {}, false, signedIn.session_token);
          } catch (_) {}
          throw new Error("Only UChat admin accounts can upload APK releases.");
        }

        adminApkSession = signedIn;
        adminApkPasswordInput.value = "";
        adminApkLoginForm.classList.add("hidden");
        adminApkPanel.classList.remove("hidden");
        await loadLatestApkRelease();
      } catch (err) {
        adminApkLoginErrorEl.textContent = err.message || "Admin sign-in failed.";
        adminApkLoginErrorEl.classList.remove("hidden");
      } finally {
        adminApkLoginBtn.disabled = false;
        adminApkLoginBtn.textContent = "Sign In as Admin";
      }
    });
  }

  if (adminApkFileInput) {
    adminApkFileInput.addEventListener("change", () => {
      const file = adminApkFileInput.files?.[0];
      if (!file) {
        adminApkFileInfoEl.textContent = "Choose a signed UChat .apk file";
        return;
      }
      adminApkFileInfoEl.textContent = `${file.name} (${formatFileSize(file.size)})`;
      if (!adminApkVersionInput.value.trim()) {
        const verMatch = file.name.match(/v?(\d+\.\d+(?:\.\d+)?)/i);
        if (verMatch && verMatch[1]) {
          adminApkVersionInput.value = verMatch[1];
        }
      }
    });
  }

  if (adminCopyDirectLinkBtn) {
    adminCopyDirectLinkBtn.addEventListener("click", async () => {
      const directLink = `${window.location.origin}/download-apk`;
      const originalText = adminCopyDirectLinkBtn.textContent;
      try {
        await navigator.clipboard.writeText(directLink);
        adminCopyDirectLinkBtn.textContent = "Copied!";
      } catch (_) {
        window.prompt("Copy direct APK download link:", directLink);
      }
      setTimeout(() => {
        adminCopyDirectLinkBtn.textContent = originalText;
      }, 1800);
    });
  }

  if (adminApkUploadForm) {
    adminApkUploadForm.addEventListener("submit", async (e) => {
      e.preventDefault();
      if (apkUploadInProgress) return;
      resetAdminUploadFeedback();

      const token = getActiveAdminToken();
      if (!token) {
        adminApkPanel.classList.add("hidden");
        adminApkLoginForm.classList.remove("hidden");
        return;
      }

      const file = adminApkFileInput.files?.[0];
      if (!file) {
        adminApkUploadErrorEl.textContent = "Please select a .apk file to upload.";
        adminApkUploadErrorEl.classList.remove("hidden");
        return;
      }
      if (!file.name.toLowerCase().endsWith(".apk")) {
        adminApkUploadErrorEl.textContent = "Please select a valid Android .apk file.";
        adminApkUploadErrorEl.classList.remove("hidden");
        return;
      }

      const versionName = adminApkVersionInput.value.trim();
      const buildNumber = parseInt(adminApkBuildInput.value, 10) || 1;
      const releaseNotes = adminApkNotesInput.value.trim();
      if (!versionName) {
        adminApkUploadErrorEl.textContent = "Please enter a version name (e.g., 1.15).";
        adminApkUploadErrorEl.classList.remove("hidden");
        return;
      }

      apkUploadInProgress = true;
      adminApkUploadBtn.disabled = true;
      adminApkUploadBtn.textContent = "Uploading APK...";
      adminApkProgressWrap.classList.remove("hidden");
      adminApkProgressBar.style.width = "2%";
      adminApkProgressText.textContent = "Starting upload...";

      try {
        const uploadedUrl = await uploadApkBinaryToStorage(file, token, (loaded, total) => {
          const pct = Math.min(100, Math.round((loaded / Math.max(total, 1)) * 100));
          adminApkProgressBar.style.width = `${pct}%`;
          adminApkProgressText.textContent = `Uploading ${pct}% (${formatFileSize(loaded)} / ${formatFileSize(total)})`;
        });

        adminApkProgressBar.style.width = "100%";
        adminApkProgressText.textContent = "Publishing release metadata...";

        const basePublicUrl = uploadedUrl ||
          `${config.url}/storage/v1/object/public/uchat-media/${APK_STORAGE_PATH}`;
        const publicDownloadUrl = `${basePublicUrl}${basePublicUrl.includes("?") ? "&" : "?"}v=${Date.now()}`;
        const published = await rpc(
          "uchat_admin_publish_apk_release",
          {
            p_version_name: versionName,
            p_build_number: buildNumber,
            p_file_name: file.name,
            p_file_size_bytes: file.size,
            p_download_url: publicDownloadUrl,
            p_storage_path: APK_STORAGE_PATH,
            p_release_notes: releaseNotes
          },
          false,
          token
        );

        applyLatestApkToButtons(published);
        adminApkFileInput.value = "";
        adminApkFileInfoEl.textContent = "Choose a signed UChat .apk file";
        adminApkProgressText.textContent = "Upload complete!";
        adminApkUploadSuccessEl.textContent =
          `Published UChat v${versionName} (Build ${buildNumber})! All Download UChat buttons & /download-apk now serve this APK.`;
        adminApkUploadSuccessEl.classList.remove("hidden");
      } catch (err) {
        adminApkProgressWrap.classList.add("hidden");
        adminApkUploadErrorEl.textContent = err.message || "Failed to upload APK.";
        adminApkUploadErrorEl.classList.remove("hidden");
      } finally {
        apkUploadInProgress = false;
        adminApkUploadBtn.disabled = false;
        adminApkUploadBtn.textContent = "Upload & Publish Latest APK";
      }
    });
  }

  refreshQrBtn.addEventListener("click", startQrSession);
  changeServerBtn.addEventListener("click", () => {
    clearQrTimers();
    cfgUrlInput.value = config.url;
    cfgKeyInput.value = config.anonKey;
    showScreen("setup");
  });
  refreshChatsBtn.addEventListener("click", () => {
    refreshConversations();
    if (activeConversationId) refreshMessages(activeConversationId);
  });
  chatSearchInput.addEventListener("input", renderConversations);
  logoutBtn.addEventListener("click", async () => {
    try {
      await rpc("uchat_signout", {}, true);
    } catch (_) {}
    handleSessionRevoked();
  });

  // Boot
  if (config.url && config.anonKey) {
    bootFromRoute();
  } else {
    showScreen("setup");
  }
})();
