use std::{
    collections::HashMap,
    net::{Ipv4Addr, SocketAddr},
    sync::Arc,
};

use axum::{
    extract::{
        ws::{Message, WebSocket, WebSocketUpgrade},
        Query, State,
    },
    response::{Html, IntoResponse, Response},
    routing::{get, post},
    Json, Router,
};
use base64::{engine::general_purpose, Engine};
use futures_util::{SinkExt, StreamExt};
use qrcode::QrCode;
use rand::{distributions::Alphanumeric, Rng};
use serde::Serialize;
use serde_json::{json, Value};
use tauri::{
    menu::{Menu, MenuItemBuilder, PredefinedMenuItem, Submenu},
    AppHandle, Manager, WebviewUrl, WebviewWindowBuilder,
};
use tokio::{
    net::TcpListener,
    sync::{mpsc, Mutex},
};
use tower_http::cors::CorsLayer;

const PORT: u16 = 39281;

#[derive(Clone)]
struct AppState {
    sessions: Arc<Mutex<HashMap<String, Session>>>,
    hosts: Vec<HostOption>,
    app_handle: AppHandle,
}

#[derive(Default)]
struct Session {
    token: String,
    viewer: Option<mpsc::UnboundedSender<Message>>,
    sender: Option<mpsc::UnboundedSender<Message>>,
}

#[derive(Clone, Serialize)]
struct HostOption {
    label: String,
    address: String,
    recommended: bool,
}

#[derive(Serialize)]
struct SessionResponse {
    version: u8,
    role: &'static str,
    #[serde(rename = "wsUrl")]
    ws_url: String,
    #[serde(rename = "viewerWsUrl")]
    viewer_ws_url: String,
    #[serde(rename = "sessionId")]
    session_id: String,
    token: String,
    quality: String,
    #[serde(rename = "httpUrl")]
    http_url: String,
    #[serde(rename = "qrDataUrl")]
    qr_data_url: String,
}

#[derive(Serialize)]
struct HostsResponse {
    hosts: Vec<HostOption>,
}

#[derive(Serialize)]
struct DiagnosticsResponse {
    session_count: usize,
    active_session_id: Option<String>,
    viewer_connected: bool,
    sender_connected: bool,
    sessions: Vec<SessionDiagnostic>,
}

#[derive(Serialize)]
struct SessionDiagnostic {
    #[serde(rename = "sessionId")]
    session_id: String,
    viewer_connected: bool,
    sender_connected: bool,
}

#[derive(Serialize)]
struct FullscreenResponse {
    fullscreen: bool,
}

#[derive(Serialize)]
struct OpenUrlResponse {
    ok: bool,
}

pub fn run() {
    tauri::Builder::default()
        .menu(|handle| {
            let about_item = MenuItemBuilder::with_id("about-droidmirr", "About Droidmirr")
                .build(handle)?;

            Menu::with_items(
                handle,
                &[
                    &Submenu::with_items(
                        handle,
                        "Droidmirr",
                        true,
                        &[
                            &about_item,
                            &PredefinedMenuItem::separator(handle)?,
                            &PredefinedMenuItem::services(handle, None)?,
                            &PredefinedMenuItem::separator(handle)?,
                            &PredefinedMenuItem::hide(handle, None)?,
                            &PredefinedMenuItem::hide_others(handle, None)?,
                            &PredefinedMenuItem::show_all(handle, None)?,
                            &PredefinedMenuItem::separator(handle)?,
                            &PredefinedMenuItem::quit(handle, None)?,
                        ],
                    )?,
                    &Submenu::with_items(
                        handle,
                        "Edit",
                        true,
                        &[
                            &PredefinedMenuItem::undo(handle, None)?,
                            &PredefinedMenuItem::redo(handle, None)?,
                            &PredefinedMenuItem::separator(handle)?,
                            &PredefinedMenuItem::cut(handle, None)?,
                            &PredefinedMenuItem::copy(handle, None)?,
                            &PredefinedMenuItem::paste(handle, None)?,
                            &PredefinedMenuItem::select_all(handle, None)?,
                        ],
                    )?,
                    &Submenu::with_items(
                        handle,
                        "View",
                        true,
                        &[&PredefinedMenuItem::fullscreen(handle, None)?],
                    )?,
                    &Submenu::with_items(
                        handle,
                        "Window",
                        true,
                        &[
                            &PredefinedMenuItem::minimize(handle, None)?,
                            &PredefinedMenuItem::maximize(handle, None)?,
                            &PredefinedMenuItem::separator(handle)?,
                            &PredefinedMenuItem::close_window(handle, None)?,
                        ],
                    )?,
                ],
            )
        })
        .on_menu_event(|app, event| {
            if event.id().0.as_str() == "about-droidmirr" {
                open_about_modal(app);
            }
        })
        .setup(|app| {
            let app_handle = app.handle().clone();
            std::thread::spawn(move || {
                let runtime = tokio::runtime::Runtime::new().expect("create tokio runtime");
                runtime.block_on(async {
                    if let Err(error) = run_receiver_server(app_handle).await {
                        eprintln!("receiver server failed: {error:?}");
                    }
                });
            });

            WebviewWindowBuilder::new(
                app,
                "main",
                WebviewUrl::External(format!("http://127.0.0.1:{PORT}").parse().unwrap()),
            )
            .title("Droidmirr")
            .inner_size(1180.0, 820.0)
            .min_inner_size(900.0, 620.0)
            .build()?;

            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("error while running tauri application");
}

async fn run_receiver_server(app_handle: AppHandle) -> anyhow::Result<()> {
    let hosts = available_hosts();
    let state = AppState {
        sessions: Arc::new(Mutex::new(HashMap::new())),
        hosts,
        app_handle,
    };

    let app = Router::new()
        .route("/", get(index))
        .route("/app.js", get(app_js))
        .route("/styles.css", get(styles_css))
        .route("/assets/app-icon.png", get(app_icon_png))
        .route("/assets/light-mode.svg", get(light_mode_svg))
        .route("/assets/dark-mode.svg", get(dark_mode_svg))
        .route("/api/hosts", get(list_hosts))
        .route("/api/diagnostics", get(diagnostics))
        .route("/api/session", get(create_session))
        .route("/api/fullscreen/toggle", post(toggle_fullscreen))
        .route("/api/open-url", post(open_url))
        .route("/signal", get(signal))
        .layer(CorsLayer::permissive())
        .with_state(state);

    let listener = TcpListener::bind(SocketAddr::from(([0, 0, 0, 0], PORT))).await?;
    axum::serve(listener, app).await?;
    Ok(())
}

async fn index() -> Html<&'static str> {
    Html(include_str!("../../public/index.html"))
}

async fn app_js() -> Response {
    (
        [("content-type", "application/javascript; charset=utf-8")],
        include_str!("../../public/app.js"),
    )
        .into_response()
}

fn open_about_modal(app: &AppHandle) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = window.set_focus();
        let _ = window.eval("window.dispatchEvent(new Event('open-droidmirr-about'))");
    }
}

async fn styles_css() -> Response {
    (
        [("content-type", "text/css; charset=utf-8")],
        include_str!("../../public/styles.css"),
    )
        .into_response()
}

async fn app_icon_png() -> Response {
    (
        [("content-type", "image/png")],
        include_bytes!("../icons/icon.png").as_slice(),
    )
        .into_response()
}

async fn light_mode_svg() -> Response {
    (
        [("content-type", "image/svg+xml; charset=utf-8")],
        include_str!("../../public/assets/light-mode.svg"),
    )
        .into_response()
}

async fn dark_mode_svg() -> Response {
    (
        [("content-type", "image/svg+xml; charset=utf-8")],
        include_str!("../../public/assets/dark-mode.svg"),
    )
        .into_response()
}

async fn toggle_fullscreen(State(state): State<AppState>) -> Json<FullscreenResponse> {
    let fullscreen = state
        .app_handle
        .get_webview_window("main")
        .and_then(|window| {
            let next = !window.is_fullscreen().unwrap_or(false);
            window.set_fullscreen(next).ok()?;
            Some(next)
        })
        .unwrap_or(false);

    Json(FullscreenResponse { fullscreen })
}

async fn open_url(Query(params): Query<HashMap<String, String>>) -> Json<OpenUrlResponse> {
    let Some(url) = params.get("url") else {
        return Json(OpenUrlResponse { ok: false });
    };

    if !matches!(
        url.as_str(),
        "https://droidmirr.limi.art" | "https://droidmirr.limi.art/" | "https://x.com/000Limi"
    ) {
        return Json(OpenUrlResponse { ok: false });
    }

    let ok = std::process::Command::new("open")
        .arg(url)
        .status()
        .map(|status| status.success())
        .unwrap_or(false);

    Json(OpenUrlResponse { ok })
}

async fn list_hosts(State(state): State<AppState>) -> Json<HostsResponse> {
    Json(HostsResponse {
        hosts: state.hosts.clone(),
    })
}

async fn diagnostics(
    State(state): State<AppState>,
    Query(params): Query<HashMap<String, String>>,
) -> Json<DiagnosticsResponse> {
    let active_session_id = params.get("sessionId").cloned();
    let sessions = state.sessions.lock().await;
    let session = active_session_id
        .as_deref()
        .and_then(|session_id| sessions.get(session_id));

    Json(DiagnosticsResponse {
        session_count: sessions.len(),
        active_session_id,
        viewer_connected: session
            .and_then(|session| session.viewer.as_ref())
            .is_some(),
        sender_connected: session
            .and_then(|session| session.sender.as_ref())
            .is_some(),
        sessions: sessions
            .iter()
            .map(|(session_id, session)| SessionDiagnostic {
                session_id: session_id.clone(),
                viewer_connected: session.viewer.is_some(),
                sender_connected: session.sender.is_some(),
            })
            .collect(),
    })
}

async fn create_session(
    State(state): State<AppState>,
    Query(params): Query<HashMap<String, String>>,
) -> Json<SessionResponse> {
    let session_id = random_hex(4);
    let token = random_token(16);
    let quality = normalize_quality(params.get("quality").map(String::as_str));
    let host = normalize_host(params.get("host").map(String::as_str), &state.hosts);
    let ws_url = format!("ws://{host}:{PORT}/signal");
    let viewer_ws_url = format!("ws://127.0.0.1:{PORT}/signal");
    let http_url = format!("http://{host}:{PORT}");
    let payload = json!({
        "version": 1,
        "role": "android-screen-share-receiver",
        "wsUrl": ws_url,
        "sessionId": session_id,
        "token": token,
        "quality": quality,
    });
    let qr_data_url = qr_data_url(&payload.to_string());

    state.sessions.lock().await.insert(
        session_id.clone(),
        Session {
            token: token.clone(),
            ..Session::default()
        },
    );

    Json(SessionResponse {
        version: 1,
        role: "android-screen-share-receiver",
        ws_url,
        viewer_ws_url,
        session_id,
        token,
        quality,
        http_url,
        qr_data_url,
    })
}

async fn signal(ws: WebSocketUpgrade, State(state): State<AppState>) -> impl IntoResponse {
    ws.on_upgrade(move |socket| handle_socket(socket, state))
}

async fn handle_socket(socket: WebSocket, state: AppState) {
    let (mut sink, mut stream) = socket.split();
    let (tx, mut rx) = mpsc::unbounded_channel::<Message>();
    let mut current_session_id: Option<String> = None;
    let mut current_role: Option<String> = None;

    let writer = tokio::spawn(async move {
        while let Some(message) = rx.recv().await {
            if sink.send(message).await.is_err() {
                break;
            }
        }
    });

    while let Some(Ok(message)) = stream.next().await {
        let Message::Text(text) = message else {
            continue;
        };
        let Ok(value) = serde_json::from_str::<Value>(&text) else {
            send_json(&tx, json!({ "type": "error", "reason": "invalid_json" }));
            continue;
        };

        if value.get("type").and_then(Value::as_str) == Some("join") {
            let role = value.get("role").and_then(Value::as_str).unwrap_or("");
            let session_id = value.get("sessionId").and_then(Value::as_str).unwrap_or("");
            let token = value.get("token").and_then(Value::as_str).unwrap_or("");

            let mut sessions = state.sessions.lock().await;
            let Some(session) = sessions.get_mut(session_id) else {
                send_json(&tx, json!({ "type": "error", "reason": "unauthorized" }));
                break;
            };
            if session.token != token {
                send_json(&tx, json!({ "type": "error", "reason": "unauthorized" }));
                break;
            }

            current_session_id = Some(session_id.to_string());
            current_role = Some(role.to_string());
            if role == "viewer" {
                session.viewer = Some(tx.clone());
            } else if role == "sender" {
                session.sender = Some(tx.clone());
            }

            send_json(
                &tx,
                json!({ "type": "joined", "role": role, "sessionId": session_id }),
            );
            notify_peer_ready(session);
            continue;
        }

        let Some(session_id) = current_session_id.as_deref() else {
            send_json(&tx, json!({ "type": "error", "reason": "not_joined" }));
            continue;
        };
        let Some(role) = current_role.as_deref() else {
            send_json(&tx, json!({ "type": "error", "reason": "not_joined" }));
            continue;
        };

        let sessions = state.sessions.lock().await;
        if let Some(session) = sessions.get(session_id) {
            let peer = if role == "viewer" {
                session.sender.as_ref()
            } else {
                session.viewer.as_ref()
            };
            if let Some(peer_tx) = peer {
                let _ = peer_tx.send(Message::Text(value.to_string()));
            }
        }
    }

    if let (Some(session_id), Some(role)) = (current_session_id, current_role) {
        let mut sessions = state.sessions.lock().await;
        if let Some(session) = sessions.get_mut(&session_id) {
            if role == "viewer" {
                session.viewer = None;
                if let Some(peer) = &session.sender {
                    send_json(
                        peer,
                        json!({ "type": "peer-disconnected", "peer": "viewer" }),
                    );
                }
            } else if role == "sender" {
                session.sender = None;
                if let Some(peer) = &session.viewer {
                    send_json(
                        peer,
                        json!({ "type": "peer-disconnected", "peer": "sender" }),
                    );
                }
            }
        }
    }

    writer.abort();
}

fn notify_peer_ready(session: &Session) {
    if let (Some(viewer), Some(sender)) = (&session.viewer, &session.sender) {
        send_json(viewer, json!({ "type": "peer-ready", "peer": "sender" }));
        send_json(sender, json!({ "type": "peer-ready", "peer": "viewer" }));
    }
}

fn send_json(tx: &mpsc::UnboundedSender<Message>, value: Value) {
    let _ = tx.send(Message::Text(value.to_string()));
}

fn qr_data_url(payload: &str) -> String {
    let code = QrCode::new(payload.as_bytes()).expect("create qr code");
    let svg = code
        .render::<qrcode::render::svg::Color>()
        .min_dimensions(320, 320)
        .dark_color(qrcode::render::svg::Color("#000000"))
        .light_color(qrcode::render::svg::Color("#ffffff"))
        .build();
    format!(
        "data:image/svg+xml;base64,{}",
        general_purpose::STANDARD.encode(svg.as_bytes())
    )
}

fn normalize_quality(value: Option<&str>) -> String {
    match value {
        Some("smooth") => "smooth".to_string(),
        Some("high") => "high".to_string(),
        _ => "standard".to_string(),
    }
}

fn normalize_host(value: Option<&str>, hosts: &[HostOption]) -> String {
    if let Some(value) = value {
        if hosts.iter().any(|host| host.address == value) {
            return value.to_string();
        }
    }
    hosts
        .iter()
        .find(|host| host.recommended)
        .or_else(|| hosts.first())
        .map(|host| host.address.clone())
        .unwrap_or_else(|| Ipv4Addr::LOCALHOST.to_string())
}

fn random_hex(bytes: usize) -> String {
    let mut rng = rand::thread_rng();
    (0..bytes)
        .map(|_| format!("{:02X}", rng.gen::<u8>()))
        .collect::<Vec<_>>()
        .join("")
}

fn random_token(length: usize) -> String {
    rand::thread_rng()
        .sample_iter(&Alphanumeric)
        .take(length)
        .map(char::from)
        .collect()
}

fn available_hosts() -> Vec<HostOption> {
    let mut hosts = Vec::new();

    if let Ok(interfaces) = get_if_addrs::get_if_addrs() {
        for interface in interfaces {
            let std::net::IpAddr::V4(ip) = interface.ip() else {
                continue;
            };
            if ip.is_loopback() || ip.is_link_local() || is_virtual_interface(&interface.name) {
                continue;
            }
            let address = ip.to_string();
            if hosts.iter().any(|host: &HostOption| host.address == address) {
                continue;
            }
            hosts.push(HostOption {
                label: format!("{} ({address})", interface.name),
                address,
                recommended: hosts.is_empty(),
            });
        }
    }

    if hosts.is_empty() {
        hosts.push(HostOption {
            label: "Localhost (127.0.0.1)".to_string(),
            address: Ipv4Addr::LOCALHOST.to_string(),
            recommended: true,
        });
    }

    hosts
}

fn is_virtual_interface(name: &str) -> bool {
    let lower = name.to_ascii_lowercase();
    ["utun", "awdl", "llw", "bridge", "docker", "vbox", "vmnet"]
        .iter()
        .any(|prefix| lower.starts_with(prefix))
}
