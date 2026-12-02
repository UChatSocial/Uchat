(() => {
  "use strict";

  // Runtime state held strictly in memory (never written to localStorage/sessionStorage)
  let config = {
    url: sanitizeUrl(window.UCHAT_WEB_CONFIG?.SUPABASE_URL || ""),
    anonKey: (window.UCHAT_WEB_CONFIG?.SUPABASE_ANON_KEY || "").trim()
  };

  let activeSession = null; // { user_id, username, display_name, session_token, session_id }
  let qrState = null;       // { qr_code, poll_secret, pairing_code, expires_at }
  let qrPollTimer = null;
  let qrCountdownTimer = null;
  let realtimeSocket = null;
  let heartbeatTimer = null;
  let fallbackPollTimer = null;
  let refSeq = 1;

  let conversations = [];
  let activeConversationId = null;
  let messagesByConv = new Map();

  // DOM refs
  const setupScreen = document.getElementById("setup-screen");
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

  const meAvatarEl = document.getElementById("me-avatar");
  const meNameEl = document.getElementById("me-name");
  const meUsernameEl = document.getElementById("me-username");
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
  const composerForm = document.getElementById("composer-form");
  const messageInput = document.getElementById("message-input");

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
          const rows = req.result || [];
          rows.sort((a, b) => new Date(a.created_at) - new Date(b.created_at));
          resolve(rows);
        };
        req.onerror = () => resolve([]);
      });
    } catch (_) {
      return [];
    }
  }

  async function rpc(fnName, body = {}, useSession = false) {
    const headers = {
      apikey: config.anonKey,
      Authorization: `Bearer ${config.anonKey}`,
      "Content-Type": "application/json",
      Accept: "application/json"
    };
    if (useSession && activeSession?.session_token) {
      headers["x-uchat-token"] = activeSession.session_token;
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
    qrScreen.classList.toggle("hidden", name !== "qr");
    workspaceScreen.classList.toggle("hidden", name !== "workspace");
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
  async function collectWebLoginContext() {
    const now = new Date();
    const loginDate = now.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" });
    const loginTime = now.toLocaleTimeString("en-US", { hour: "2-digit", minute: "2-digit", hour12: true });
    if (cachedWebGeo) {
      return { ...cachedWebGeo, loginDate, loginTime };
    }
    let ip = "Unavailable";
    let location = "Unavailable";
    try {
      const ctrl = new AbortController();
      const timer = setTimeout(() => ctrl.abort(), 2500);
      const resp = await fetch("https://ipwho.is/", { signal: ctrl.signal, headers: { Accept: "application/json" } });
      clearTimeout(timer);
      if (resp.ok) {
        const data = await resp.json();
        if (data && data.success !== false) {
          if (data.ip) ip = String(data.ip).slice(0, 64);
          const parts = [data.city, data.region, data.country].filter(Boolean);
          if (parts.length) location = parts.join(", ").slice(0, 120);
        }
      }
    } catch (_) {}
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
      collectWebLoginContext().catch(() => {});
      const created = await rpc("uchat_web_create_qr", {
        p_device_name: info.deviceName,
        p_platform: info.platform
      });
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
          pullPhoneHistorySync();
          refreshConversations();
          if (activeConversationId) refreshMessages(activeConversationId);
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
      if (!activeSession) return;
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
    }, 8000);
  }

  function handleSessionRevoked() {
    disconnectRealtime();
    activeSession = null;
    activeConversationId = null;
    conversations = [];
    messagesByConv.clear();
    startQrSession();
  }

  function convTitle(conv) {
    if (conv.kind === "group") return conv.title || "Group Chat";
    const uid = activeSession?.user_id;
    const members = Array.isArray(conv.member_uids) ? conv.member_uids : [];
    if (members.length === 1 && members[0] === uid) return "Saved Messages (You)";
    const peer = members.find((m) => m !== uid);
    if (!peer) return conv.title || "Conversation";
    const names = conv.member_names || {};
    const usernames = conv.member_usernames || {};
    return names[peer] || (usernames[peer] ? `@${usernames[peer]}` : "UChat User");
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
      const av = document.createElement("div");
      av.className = "avatar";
      av.textContent = title.slice(0, 1).toUpperCase();

      const body = document.createElement("div");
      body.className = "conv-body";
      const tEl = document.createElement("div");
      tEl.className = "conv-title";
      tEl.textContent = title;
      const pEl = document.createElement("div");
      pEl.className = "conv-preview";
      pEl.textContent = conv.last_message_text || "No messages yet";

      body.appendChild(tEl);
      body.appendChild(pEl);
      btn.appendChild(av);
      btn.appendChild(body);
      convListEl.appendChild(btn);
    });
  }

  function renderMessages(convId) {
    const list = messagesByConv.get(convId) || [];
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
        sender.className = "msg-sender";
        sender.textContent = msg.sender_name;
        bubble.appendChild(sender);
      }

      if (msg.message_type === "image" && isSafeMediaUrl(msg.media_url)) {
        const img = document.createElement("img");
        img.className = "msg-img";
        img.src = msg.media_url;
        img.alt = "Shared photo";
        bubble.appendChild(img);
      }

      const bodyText = document.createElement("div");
      bodyText.textContent = msg.deleted
        ? "This message was deleted"
        : (msg.text || (msg.message_type !== "text" ? `[${msg.message_type}]` : ""));
      bubble.appendChild(bodyText);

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
      conversations = rows;
      cachePutAll("conversations", rows);
      renderConversations();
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
      const existing = messagesByConv.get(convId) || [];
      const mergedMap = new Map();
      existing.forEach((m) => mergedMap.set(m.id, m));
      ordered.forEach((m) => mergedMap.set(m.id, m));
      const merged = Array.from(mergedMap.values()).sort(
        (a, b) => new Date(a.created_at) - new Date(b.created_at)
      );
      messagesByConv.set(convId, merged);
      cachePutAll("messages", ordered);
      if (activeConversationId === convId) {
        renderMessages(convId);
      }
    }
  }

  async function selectConversation(convId) {
    activeConversationId = convId;
    const conv = conversations.find((c) => c.id === convId);
    if (!conv) return;
    emptyChatEl.classList.add("hidden");
    activeChatEl.classList.remove("hidden");

    const title = convTitle(conv);
    peerAvatarEl.textContent = title.slice(0, 1).toUpperCase();
    peerTitleEl.textContent = title;
    peerSubtitleEl.textContent = conv.kind === "group"
      ? `${(conv.member_uids || []).length} members`
      : "Synced with UChat";

    renderConversations();

    const cached = await cacheLoadMessages(convId);
    if (cached.length && !messagesByConv.has(convId)) {
      messagesByConv.set(convId, cached);
    }
    renderMessages(convId);
    refreshMessages(convId);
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
    const displayName = activeSession.display_name || activeSession.username || "UChat User";
    meAvatarEl.textContent = displayName.slice(0, 1).toUpperCase();
    meNameEl.textContent = displayName;
    meUsernameEl.textContent = activeSession.username ? `@${activeSession.username}` : "";

    const cachedConvs = await cacheLoadConversations();
    if (cachedConvs.length) {
      conversations = cachedConvs.sort((a, b) => new Date(b.last_message_at) - new Date(a.last_message_at));
      renderConversations();
    }
    await pullPhoneHistorySync();
    await refreshConversations();
    connectRealtime();
  }

  composerForm.addEventListener("submit", async (e) => {
    e.preventDefault();
    const text = messageInput.value.trim();
    if (!text || !activeConversationId || !activeSession) return;
    const conv = conversations.find((c) => c.id === activeConversationId);
    if (!conv) return;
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
    config = { url: cleanUrl, anonKey: cleanKey };
    startQrSession();
  });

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
    startQrSession();
  } else {
    showScreen("setup");
  }
})();
