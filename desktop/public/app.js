const statusEl = document.querySelector("#status");
const statusNoteEl = document.querySelector("#statusNote");
const qrEl = document.querySelector("#qr");
const receiverUrlEl = document.querySelector("#receiverUrl");
const sessionIdEl = document.querySelector("#sessionId");
const shellEl = document.querySelector(".shell");
const videoEl = document.querySelector("#remoteVideo");
const videoFrameEl = document.querySelector("#videoFrame");
const emptyStateEl = document.querySelector("#emptyState");
const streamBadgeEl = document.querySelector("#streamBadge");
const fullscreenButton = document.querySelector("#fullscreenButton");
const stopButton = document.querySelector("#stopButton");
const copyReceiverButton = document.querySelector("#copyReceiverButton");
const debugToggleButton = document.querySelector("#debugToggleButton");
const debugSection = document.querySelector(".debug-section");
const panelToggleButton = document.querySelector("#panelToggleButton");
const qualityButtons = Array.from(document.querySelectorAll(".quality-option"));
const languageToggleButton = document.querySelector("#languageToggleButton");
const themeToggleButton = document.querySelector("#themeToggleButton");
const themeToggleIcon = document.querySelector("#themeToggleIcon");
const hostSelect = document.querySelector("#hostSelect");
const diagnosticsList = document.querySelector("#diagnosticsList");
const aboutModal = document.querySelector("#aboutModal");
const aboutCloseButton = document.querySelector("#aboutCloseButton");

const translations = {
  en: {
    eyebrow: "Local receiver",
    title: "Droidmirr Screen",
    waitingTitle: "Waiting for Android screen",
    waitingHint: "Scan the QR code with the Android sender app.",
    statusLabel: "Status",
    receiverLabel: "Receiver",
    sessionLabel: "Session",
    resolutionLabel: "Resolution",
    diagnosticsLabel: "Diagnostics",
    smooth: "Smooth",
    standard: "Standard",
    high: "High",
    stopSharing: "Stop sharing",
    fullScreen: "Full screen",
    exitFullScreen: "Exit full screen",
    starting: "Starting",
    failedStart: "Failed to start receiver",
    waitingSender: "Waiting for sender",
    ready: "Ready",
    senderConnected: "Sender connected",
    senderDisconnected: "Connection lost",
    signalRetry: "Signal disconnected, retrying",
    streaming: "Streaming",
    stopped: "Stopped",
    disconnectedHelp: "Sharing has stopped. Scan the QR code again to reconnect.",
    streamBadge: "Sharing",
    copy: "Copy",
    copied: "Copied",
    showDebug: "Show diagnostics",
    hideDebug: "Hide diagnostics",
    collapseSidebar: "Collapse sidebar",
    expandSidebar: "Expand sidebar",
    errorPrefix: "Error",
    peerPrefix: "Peer",
    diagReceiver: "Receiver service",
    diagViewer: "Mac viewer",
    diagSender: "Android sender",
    diagVideo: "Video track",
    diagOn: "Ready",
    diagOff: "Waiting",
    switchToLight: "Switch to light mode",
    switchToDark: "Switch to dark mode",
    closeAbout: "Close",
    aboutVersion: "Version",
    aboutSummary: "Droidmirr receives Android screen sharing over local Wi-Fi for live demos, meetings, classes, and product walkthroughs on Mac.",
    aboutConnectionTitle: "Connection",
    aboutConnectionText: "QR pairing over local Wi-Fi. No remote account required.",
    aboutPrivacyTitle: "Privacy",
    aboutPrivacyText: "Screen video is received by this Mac on the current Wi-Fi network.",
    aboutSupportTitle: "Support",
    aboutSupportText: "Use diagnostics in the receiver panel when connection status needs checking.",
    aboutWebsite: "Website",
    aboutXLink: "X",
    aboutCopyright: "Copyright 2026 Droidmirr. Built for Android to Mac screen sharing."
  },
  zh: {
    eyebrow: "本地接收端",
    title: "Droidmirr Screen",
    waitingTitle: "等待安卓屏幕",
    waitingHint: "使用安卓端扫描二维码。",
    statusLabel: "状态",
    receiverLabel: "接收地址",
    sessionLabel: "会话",
    resolutionLabel: "清晰度",
    diagnosticsLabel: "诊断",
    smooth: "流畅",
    standard: "普通",
    high: "高清",
    stopSharing: "停止共享",
    fullScreen: "全屏",
    exitFullScreen: "退出全屏",
    starting: "启动中",
    failedStart: "接收端启动失败",
    waitingSender: "等待发送端",
    ready: "就绪",
    senderConnected: "发送端已连接",
    senderDisconnected: "连接已断开",
    signalRetry: "信令断开，正在重试",
    streaming: "共享中",
    stopped: "已停止",
    disconnectedHelp: "共享已停止。如需继续，请重新扫码连接。",
    streamBadge: "共享中",
    copy: "复制",
    copied: "已复制",
    showDebug: "显示诊断",
    hideDebug: "隐藏诊断",
    collapseSidebar: "收起侧栏",
    expandSidebar: "展开侧栏",
    errorPrefix: "错误",
    peerPrefix: "连接",
    diagReceiver: "接收服务",
    diagViewer: "Mac 端",
    diagSender: "安卓端",
    diagVideo: "视频画面",
    diagOn: "正常",
    diagOff: "等待",
    switchToLight: "切换到亮色模式",
    switchToDark: "切换到暗色模式",
    closeAbout: "关闭",
    aboutVersion: "版本",
    aboutSummary: "Droidmirr 通过本地 Wi-Fi 接收安卓屏幕，适合会议、课堂、现场演示和产品讲解。",
    aboutConnectionTitle: "连接方式",
    aboutConnectionText: "二维码配对，仅使用本地网络，不需要远程账号。",
    aboutPrivacyTitle: "隐私",
    aboutPrivacyText: "屏幕画面由当前 Mac 在同一 Wi-Fi 网络内接收。",
    aboutSupportTitle: "支持",
    aboutSupportText: "连接状态异常时，可在接收端面板查看诊断信息。",
    aboutWebsite: "官网",
    aboutXLink: "X",
    aboutCopyright: "Copyright 2026 Droidmirr。专为安卓到 Mac 投屏演示构建。"
  }
};

let session;
let ws;
let pc;
let isStreaming = false;
let hasVideoTrack = false;
let isFullscreen = false;
let selectedQuality = "standard";
let selectedHost = localStorage.getItem("screen-share-host") || "";
let selectedLanguage = localStorage.getItem("screen-share-language") || "en";
let selectedTheme = localStorage.getItem("screen-share-theme") || "dark";
let debugVisible = localStorage.getItem("screen-share-debug") === "true";
let currentStatus = { type: "key", value: "starting" };
let diagnosticsTimer;
let reconnectTimer;
window.__receiverDebug = [];

applyTranslations();
applyTheme();

init().catch((error) => {
  console.error(error);
  setStatusKey("failedStart");
});

panelToggleButton.addEventListener("click", () => {
  shellEl.classList.toggle("is-panel-open");
  updatePanelToggle();
});

fullscreenButton.addEventListener("click", async () => {
  const result = await fetch("/api/fullscreen/toggle", { method: "POST" }).then((res) => res.json());
  isFullscreen = result.fullscreen;
  shellEl.classList.toggle("is-native-fullscreen", isFullscreen);
  updateFullscreenButton();
});

stopButton.addEventListener("click", () => {
  if (!isStreaming) return;
  send({ type: "stop-sharing" });
  resetPeer("stopped");
});

copyReceiverButton.addEventListener("click", async () => {
  if (!session?.httpUrl) return;
  await copyText(session.httpUrl);
  copyReceiverButton.textContent = t("copied");
  window.setTimeout(() => {
    copyReceiverButton.textContent = t("copy");
  }, 1200);
});

debugToggleButton.addEventListener("click", () => {
  debugVisible = !debugVisible;
  localStorage.setItem("screen-share-debug", String(debugVisible));
  updateDebugVisibility();
});

qualityButtons.forEach((button) => {
  button.addEventListener("click", async () => {
    if (isStreaming || button.dataset.quality === selectedQuality) return;
    selectedQuality = button.dataset.quality;
    updateQualityButtons();
    await createSession();
  });
});

hostSelect.addEventListener("change", async () => {
  if (isStreaming) return;
  selectedHost = hostSelect.value;
  localStorage.setItem("screen-share-host", selectedHost);
  await createSession();
});

languageToggleButton.addEventListener("click", () => {
  selectedLanguage = selectedLanguage === "zh" ? "en" : "zh";
  localStorage.setItem("screen-share-language", selectedLanguage);
  applyTranslations();
});

themeToggleButton.addEventListener("click", () => {
  selectedTheme = selectedTheme === "light" ? "dark" : "light";
  localStorage.setItem("screen-share-theme", selectedTheme);
  applyTheme();
});

window.addEventListener("open-droidmirr-about", openAboutModal);

aboutCloseButton.addEventListener("click", closeAboutModal);

aboutModal.addEventListener("click", (event) => {
  if (event.target === aboutModal) closeAboutModal();
});

document.addEventListener("keydown", (event) => {
  if (event.key === "Escape") closeAboutModal();
});

document.querySelectorAll("[data-open-external]").forEach((link) => {
  link.addEventListener("click", (event) => {
    event.preventDefault();
    openExternalUrl(link.getAttribute("href") || link.href);
  });
});

async function init() {
  await loadHosts();
  await createSession();
  diagnosticsTimer = window.setInterval(updateDiagnostics, 1500);
}

async function loadHosts() {
  const data = await fetch("/api/hosts").then((res) => res.json());
  hostSelect.replaceChildren();
  data.hosts.forEach((host) => {
    const option = document.createElement("option");
    option.value = host.address;
    option.textContent = host.label;
    hostSelect.append(option);
  });
  if (!data.hosts.some((host) => host.address === selectedHost)) {
    selectedHost = data.hosts.find((host) => host.recommended)?.address || data.hosts[0]?.address || "";
  }
  hostSelect.value = selectedHost;
}

async function createSession() {
  clearReconnectTimer();
  if (ws) {
    const previous = ws;
    ws = null;
    previous.close();
  }
  const quality = selectedQuality;
  const params = new URLSearchParams({ quality });
  if (selectedHost) params.set("host", selectedHost);
  session = await fetch(`/api/session?${params}`).then((res) => res.json());
  qrEl.src = session.qrDataUrl;
  receiverUrlEl.textContent = session.httpUrl;
  copyReceiverButton.disabled = false;
  sessionIdEl.textContent = session.sessionId;
  selectedQuality = session.quality || quality;
  selectedHost = new URL(session.httpUrl).hostname;
  hostSelect.value = selectedHost;
  updateQualityButtons();
  await updateDiagnostics();
  connectSignal();
}

function connectSignal() {
  clearReconnectTimer();
  const activeSession = session;
  if (ws && ws.readyState !== WebSocket.CLOSED) {
    const previous = ws;
    ws = null;
    previous.close();
  }
  setStatusKey("waitingSender");
  ws = new WebSocket(activeSession.viewerWsUrl || activeSession.wsUrl);

  ws.addEventListener("open", () => {
    if (activeSession !== session) return;
    debug("signal open");
    send({
      type: "join",
      role: "viewer",
      sessionId: activeSession.sessionId,
      token: activeSession.token
    });
  });

  ws.addEventListener("message", async (event) => {
    if (activeSession !== session) return;
    const message = JSON.parse(event.data);
    debug(`signal ${message.type}`);
    if (message.type === "joined") setStatusKey("ready");
    if (message.type === "peer-ready") setStatusKey("senderConnected");
    if (message.type === "offer") await handleOffer(message);
    if (message.type === "candidate") await pc?.addIceCandidate(message.candidate);
    if (message.type === "peer-disconnected") resetPeer("senderDisconnected");
    if (message.type === "error") setStatusText(`${t("errorPrefix")}: ${message.reason}`);
  });

  ws.addEventListener("error", () => {
    if (activeSession !== session) return;
    debug("signal error");
    scheduleSignalReconnect(800);
  });

  ws.addEventListener("close", (event) => {
    if (activeSession !== session || event.target !== ws) return;
    debug("signal close");
    resetPeer("signalRetry");
    scheduleSignalReconnect();
  });
}

function scheduleSignalReconnect(delay = 1500) {
  if (reconnectTimer || !session) return;
  reconnectTimer = window.setTimeout(() => {
    reconnectTimer = undefined;
    connectSignal();
  }, delay);
}

function clearReconnectTimer() {
  if (!reconnectTimer) return;
  window.clearTimeout(reconnectTimer);
  reconnectTimer = undefined;
}

async function handleOffer(message) {
  if (pc) pc.close();
  pc = new RTCPeerConnection({ iceServers: [] });

  pc.addEventListener("track", (event) => {
    debug("track received");
    videoEl.srcObject = event.streams[0] || new MediaStream([event.track]);
    videoEl.hidden = false;
    emptyStateEl.hidden = true;
    videoFrameEl.classList.add("is-active");
    hasVideoTrack = true;
    streamBadgeEl.hidden = false;
    shellEl.classList.add("is-streaming");
    shellEl.classList.remove("is-panel-open");
    updatePanelToggle();
    isStreaming = true;
    stopButton.disabled = false;
    setQualityDisabled(true);
    setStatusKey("streaming");
  });

  pc.addEventListener("icecandidate", (event) => {
    if (event.candidate) {
      send({ type: "candidate", candidate: event.candidate });
    }
  });

  pc.addEventListener("connectionstatechange", () => {
    debug(`peer ${pc.connectionState}`);
    if (pc.connectionState === "connected") setStatusKey("streaming");
    if (["failed", "disconnected", "closed"].includes(pc.connectionState)) {
      resetPeerText(`${t("peerPrefix")} ${pc.connectionState}`);
    }
  });

  await pc.setRemoteDescription(message.sdp);
  const answer = await pc.createAnswer();
  await pc.setLocalDescription(answer);
  send({ type: "answer", sdp: pc.localDescription });
}

function resetPeer(statusKey) {
  if (pc) {
    pc.close();
    pc = null;
  }
  videoEl.srcObject = null;
  videoEl.hidden = true;
  isStreaming = false;
  hasVideoTrack = false;
  streamBadgeEl.hidden = true;
  shellEl.classList.remove("is-streaming");
  shellEl.classList.add("is-panel-open");
  updatePanelToggle();
  stopButton.disabled = true;
  setQualityDisabled(false);
  emptyStateEl.hidden = false;
  videoFrameEl.classList.remove("is-active");
  setStatusKey(statusKey);
  updateDiagnostics();
}

function resetPeerText(statusText) {
  if (pc) {
    pc.close();
    pc = null;
  }
  videoEl.srcObject = null;
  videoEl.hidden = true;
  isStreaming = false;
  hasVideoTrack = false;
  streamBadgeEl.hidden = true;
  shellEl.classList.remove("is-streaming");
  shellEl.classList.add("is-panel-open");
  updatePanelToggle();
  stopButton.disabled = true;
  setQualityDisabled(false);
  emptyStateEl.hidden = false;
  videoFrameEl.classList.remove("is-active");
  setStatusText(statusText);
  updateDiagnostics();
}

function send(message) {
  if (ws?.readyState !== WebSocket.OPEN) return;
  ws.send(JSON.stringify(message));
}

function setStatusKey(key) {
  currentStatus = { type: "key", value: key };
  statusEl.textContent = t(key);
  statusNoteEl.textContent = ["senderDisconnected", "signalRetry"].includes(key) ? t("disconnectedHelp") : "";
}

function setStatusText(value) {
  currentStatus = { type: "text", value };
  statusEl.textContent = value;
  statusNoteEl.textContent = t("disconnectedHelp");
}

function updatePanelToggle() {
  const isOpen = shellEl.classList.contains("is-panel-open");
  panelToggleButton.setAttribute("aria-label", isOpen ? t("collapseSidebar") : t("expandSidebar"));
  panelToggleButton.setAttribute("aria-expanded", String(isOpen));
}

function openAboutModal() {
  aboutModal.hidden = false;
}

function closeAboutModal() {
  aboutModal.hidden = true;
}

function updateFullscreenButton() {
  fullscreenButton.textContent = isFullscreen ? t("exitFullScreen") : t("fullScreen");
}

function updateQualityButtons() {
  qualityButtons.forEach((button) => {
    const isSelected = button.dataset.quality === selectedQuality;
    button.classList.toggle("is-selected", isSelected);
    button.setAttribute("aria-pressed", String(isSelected));
  });
}

function setQualityDisabled(disabled) {
  qualityButtons.forEach((button) => {
    button.disabled = disabled;
  });
  hostSelect.disabled = disabled;
}

async function updateDiagnostics() {
  if (!session) return;
  const params = new URLSearchParams({ sessionId: session.sessionId });
  const diagnostics = await fetch(`/api/diagnostics?${params}`)
    .then((res) => res.json())
    .catch(() => null);
  if (!diagnostics) return;

  const items = [
    [t("diagReceiver"), true],
    [t("diagViewer"), diagnostics.viewer_connected],
    [t("diagSender"), diagnostics.sender_connected],
    [t("diagVideo"), hasVideoTrack]
  ];
  diagnosticsList.replaceChildren(
    ...items.map(([label, ok]) => {
      const item = document.createElement("li");
      item.className = ok ? "is-ok" : "";
      item.textContent = `${label}: ${ok ? t("diagOn") : t("diagOff")}`;
      return item;
    })
  );

  if (!diagnostics.viewer_connected && !isStreaming && ws?.readyState !== WebSocket.CONNECTING) {
    debug("viewer missing, reconnect signal");
    scheduleSignalReconnect(0);
  }
}

function applyTranslations() {
  document.documentElement.lang = selectedLanguage === "zh" ? "zh-CN" : "en";
  document.querySelectorAll("[data-i18n]").forEach((element) => {
    element.textContent = t(element.dataset.i18n);
  });
  if (currentStatus.type === "key") {
    statusEl.textContent = t(currentStatus.value);
    statusNoteEl.textContent = ["senderDisconnected", "signalRetry"].includes(currentStatus.value)
      ? t("disconnectedHelp")
      : "";
  } else if (statusNoteEl.textContent) {
    statusNoteEl.textContent = t("disconnectedHelp");
  }
  languageToggleButton.textContent = selectedLanguage === "zh" ? "ZH" : "EN";
  languageToggleButton.setAttribute("aria-label", selectedLanguage === "zh" ? "切换到英文" : "Switch to Chinese");
  aboutCloseButton.setAttribute("aria-label", t("closeAbout"));
  copyReceiverButton.textContent = t("copy");
  updateDebugVisibility();
  updateThemeButton();
  updateFullscreenButton();
  updatePanelToggle();
  updateDiagnostics();
}

function updateDebugVisibility() {
  debugSection.hidden = !debugVisible;
  debugToggleButton.textContent = debugVisible ? t("hideDebug") : t("showDebug");
}

async function copyText(value) {
  if (navigator.clipboard?.writeText) {
    await navigator.clipboard.writeText(value);
    return;
  }
  const textarea = document.createElement("textarea");
  textarea.value = value;
  textarea.style.position = "fixed";
  textarea.style.opacity = "0";
  document.body.append(textarea);
  textarea.select();
  document.execCommand("copy");
  textarea.remove();
}

async function openExternalUrl(url) {
  await fetch(`/api/open-url?${new URLSearchParams({ url })}`, { method: "POST" }).catch(() => null);
}

function applyTheme() {
  document.documentElement.dataset.theme = selectedTheme;
  updateThemeButton();
}

function updateThemeButton() {
  const isLight = selectedTheme === "light";
  themeToggleButton.setAttribute("aria-label", isLight ? t("switchToDark") : t("switchToLight"));
  themeToggleButton.setAttribute("title", isLight ? t("switchToDark") : t("switchToLight"));
  themeToggleIcon.src = isLight ? "/assets/dark-mode.svg" : "/assets/light-mode.svg";
}

function t(key) {
  return translations[selectedLanguage]?.[key] || translations.en[key] || key;
}

function debug(message) {
  const entry = `${new Date().toLocaleTimeString()} ${message}`;
  window.__receiverDebug.push(entry);
  window.__receiverDebug = window.__receiverDebug.slice(-50);
  console.log(entry);
}
