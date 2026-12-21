<p align="center">
  <img src="docs/images/banner.jpg" alt="TermiusX — Offline SSH, SFTP & Terminal Studio for Android" width="100%" />
</p>

<h1 align="center">TermiusX</h1>

<p align="center">
  <strong>A 100% offline, hardware-encrypted SSH, SFTP, Port Forwarding &amp; TrueColor Terminal client for Android.</strong><br/>
  Zero accounts. Zero cloud sync. Zero telemetry. Built with Material 3 Expressive &amp; Jetpack Compose.
</p>

<p align="center">
  <a href="https://github.com/irexanon/TermiusX/releases/latest">
    <img src="https://img.shields.io/github/v/release/irexanon/TermiusX?style=for-the-badge&color=00E5FF&label=Download%20APK" alt="Latest Release APK" />
  </a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Android 7.0+" />
  <img src="https://img.shields.io/badge/100%25%20Offline-Zero%20Cloud-7C4DFF?style=for-the-badge" alt="100% Offline" />
  <img src="https://img.shields.io/badge/Encryption-AES--256--GCM-00C853?style=for-the-badge" alt="AES-256-GCM" />
</p>

---

## Why TermiusX?

Most mobile SSH tools lock basic workflows behind subscriptions, accounts, or cloud vaults. **TermiusX** puts every serious infrastructure workflow directly on your Android device — encrypted with **Android Keystore hardware security**, tuned for **60fps TrueColor rendering**, and engineered to stay connected when you switch apps or roam between Wi-Fi and 5G.

<p align="center">
  <img src="docs/images/showcase_terminal.jpg" alt="TermiusX TrueColor Terminal Workspace, In-Terminal Search, and Touch Trackpad" width="49%" />
  <img src="docs/images/showcase_suite.jpg" alt="TermiusX Hosts Vault, Dual-Pane SFTP Browser, and Port Forwarding Tunnels" width="49%" />
</p>

---

## Product Highlights

### Terminal Studio
- **60fps TrueColor VT100/xterm-256color Engine** — 24-bit RGB ANSI colors, alternate screen buffer (`vim`, `htop`, `tmux`), Unicode wide-char & emoji cell layout, bracketed paste (`?2004`), DECCKM application arrows (`?1`), SGR mouse reporting (`?1006`), and OSC 7 current-directory tracking.
- **In-Terminal Search & Text Selection** — Jump across scrollback matches (up to 25,000 lines), highlight and copy ranges, and tap detected URLs to open or copy.
- **Touch Trackpad & Customizable Shortcut Ribbon** — Long-press drag anywhere to steer the cursor, pinch-to-zoom text size, double-tap for `Tab`, remap Volume keys or Shake gestures, and customize the extra-key ribbon.
- **Full Hardware Keyboard Support** — Native `Ctrl+A`–`Ctrl+Z`, `Alt+<key>`, `F1`–`F12`, `Home`/`End`, `PgUp`/`PgDn`, and arrow navigation.
- **Live Broadcast Input Mode** — Mirror keystrokes simultaneously across selected open terminal tabs with one tap.
- **1-Tap Clone Tab & "SFTP Here"** — Duplicate any active session or jump straight into SFTP at the terminal's current remote working directory.

### SSH Networking & Multi-Host Power
- **Multi-Hop Jump Hosts & Proxies** — Chain bastion/jump hosts, SOCKS5/HTTP proxies, SSH agent forwarding, zlib compression, legacy algorithm fallback, configurable connect timeouts, and keepalives.
- **Interactive 2FA / OTP / PAM Prompts** — Real-time `keyboard-interactive` authentication dialog for TOTP codes, hardware tokens, and multi-step PAM logins.
- **Local (`-L`), Remote (`-R`) & Dynamic SOCKS5 (`-D`) Tunnels** — Guided wizard with live status indicators and **Auto-Start on Connect** support.
- **Parallel Multi-Host Snippet Runner** — Author reusable commands with `{{variable}}` placeholders and execute them concurrently across saved servers with per-host exit codes, `stdout`, and `stderr`.
- **Background Foreground Service & Network Recovery** — Persistent session notification with `WakeLock`, `Disconnect All` quick action, and automatic SSH reconnection when roaming across networks.

### Dual-Pane SFTP File Manager
- **Fast, Thread-Safe Transfers** — Dedicated SFTP channels per transfer with live progress, cancellation, and background queue tracking.
- **Full Remote File Ops** — Breadcrumb navigation, sort ascending/descending, hidden files toggle, multi-select batch delete, `mkdir`, rename, octal `chmod` editor, symlink target resolution, and file properties (size, permissions, UID/GID, timestamps).
- **Conflict Resolution & Built-in Editor** — Replace, Keep Both, or Cancel on upload collisions; edit remote config files directly with instant save-back.
- **Host-to-Host Copy & Android Share Integration** — Copy remote files directly between two open SFTP tabs, share remote files to other Android apps via `FileProvider`, or share any file from Android straight into SFTP.

### Hosts Vault, Keychain & Portability
- **Organized Local Vault** — Groups with inheritable username/port/key/jump-host/snippet defaults, pinned Favorites, custom host accent colors, per-host terminal themes & font sizes, Recent Connections strip, sorting, and bulk move/delete.
- **Complete Keychain Management** — Generate **Ed25519**, **ECDSA-256**, **RSA-4096**, or **Hardware-Backed Android Keystore ECDSA** keys; import **PEM**, **OpenSSH**, and **PuTTY `.ppk`** private keys; export `.pub` files or push keys directly to servers (`ssh-copy-id`).
- **OpenSSH `~/.ssh/config` Import & Export** — Bring your existing desktop SSH config straight into TermiusX or export anytime.
- **Quick Connect, Deep Links & Shortcuts** — Accepts `ssh user@host -p 2222`, `[ipv6]:port`, `ssh://` / `telnet://` URIs, and Android app launcher shortcuts.

---

## Security Architecture

| Layer | Implementation |
|---|---|
| **At-Rest Secrets** | Hardware-backed **Android Keystore AES-256-GCM** encrypting every saved password, private key, and passphrase in local SQLite (Room). |
| **Vault Locking** | System **Biometric / Device Credential** unlock + optional **Standalone 4–6 Digit Vault PIN** (salted PBKDF2-HMAC-SHA256) with configurable auto-lock timeout. |
| **Host Verification** | Strict TOFU (`known_hosts`) with SHA-256 fingerprint inspection and explicit MITM mismatch confirmation warning. |
| **Screen Privacy** | Optional `FLAG_SECURE` screenshot & Recents blocking with timed temporary pause (5 / 15 min) when you need a quick capture. |
| **Encrypted Backups** | Password-protected `.tvault` local backup & deduplicated restore encrypted with PBKDF2 + AES-256-GCM. |
| **Privacy Guarantee** | Zero cloud servers, zero analytics SDKs, zero backup leakage (`allowBackup="false"`). Network traffic goes exclusively to hosts you connect to. |

---

## Getting Started

### Download Pre-Built APK
Grab the latest signed release APK directly from the [GitHub Releases](https://github.com/irexanon/TermiusX/releases/latest) page and install it on any Android 7.0+ (API 24+) device.

### Build from Source
Requirements: **JDK 21** and **Android SDK**.

```bash
git clone https://github.com/irexanon/TermiusX.git
cd TermiusX
./gradlew testDebugUnitTest
./gradlew assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

---

## Tech Stack
- **UI**: Kotlin, Jetpack Compose, Material 3 Expressive, Adaptive Navigation (Compact / Medium / Expanded)
- **SSH / SFTP**: JSch (`com.github.mwiede:jsch`) + BouncyCastle (`bcprov-jdk18on`)
- **Storage**: Room SQLite (versioned non-destructive migrations) + Jetpack DataStore + Android Keystore
- **Concurrency**: Kotlin Coroutines & `StateFlow`

---

<p align="center">
  Built for engineers who want fast, private, offline-first server access in their pocket.
</p>
