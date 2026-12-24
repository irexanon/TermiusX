# TermiusX Architecture Guide

TermiusX uses a **single `:app` module** with strict feature-based packages, manual dependency injection (`AppContainer`), cohesive session delegates, and automated JVM/Robolectric tests. This is the practical sweet spot for both human senior engineering and AI-assisted development: fast builds, clear boundaries, and small, localized edits without multi-module Gradle overhead.

## Package Layout (`app/src/main/java/com/termiusx`)

```text
com.termiusx
├── MainActivity.kt              # Single-activity Compose shell, deep links, drawer & navigation chrome
├── di/
│   └── AppContainer.kt          # Manual DI container (AppDatabase, repositories, TerminalSessionManager)
├── data/
│   ├── local/                   # Room AppDatabase (v3, schema exported), Entities, DAOs, migrations
│   ├── preferences/             # DataStore UserPreferencesRepository & preference enums
│   └── repository/              # VaultRepository (Single Source of Truth + atomic backup/restore)
├── security/
│   └── VaultCrypto.kt           # Android Keystore AES-GCM secret encryption & PBKDF2 PIN hashing
├── service/
│   └── SessionForegroundService.kt  # Keeps live SSH/SFTP/tunnels alive in background
├── ssh/                         # JSch SSH chain, SFTP engine, local file workspace, SOCKS5/L/R tunnels
│   ├── SshConnectionEngine.kt
│   ├── SshConfigParser.kt
│   ├── SshKeyGenerator.kt
│   ├── SftpEngine.kt
│   ├── SftpHelpers.kt           # LocalWorkspaceManager (includes full storage access)
│   └── TunnelEngine.kt          # Tunnel lifecycle & loopback exposure helper
├── monitor/                     # Live server telemetry polling, parsers, Docker/Services/Processes, WoL
├── terminal/                    # Terminal engine & session coordinator + focused delegates
│   ├── TerminalModels.kt        # Pure JVM cell/screen/style models
│   ├── TerminalEmulator.kt      # VT/ANSI/OSC parser & buffer (strict OSC 8 URL validation)
│   ├── TerminalSessionModels.kt # Session/SFTP/transfer/multi-host state models & LiveTerminalRuntime
│   ├── TerminalSessionManager.kt# Thin coordinator for terminal tabs, prompts & network auto-reconnect
│   ├── SftpSessionDelegate.kt   # SFTP tabs, remote ops, sudo elevation & transfer queue
│   ├── TunnelSessionDelegate.kt # Port-forwarding lifecycle & auto-start tunnels
│   └── MultiHostExecDelegate.kt # Parallel headless snippet runner
└── ui/
    ├── TermiVaultViewModel.kt   # App-level state holder wired through AppContainer
    ├── theme/                   # M3 dark theme, typography, JetBrains Mono, terminal schemes, host badges
    ├── components/              # Shared M3 Expressive components & appearance sheet
    ├── onboarding/              # First-run welcome & permissions flow
    ├── security/                # Biometric/PIN lock, TOFU host-key & keyboard-interactive dialogs
    ├── vaults/                  # Hosts vault & tools (each section cleanly separated)
    │   ├── VaultsScreen.kt
    │   ├── HostEditorSheet.kt
    │   ├── HostEditorComponents.kt
    │   ├── VaultDialogs.kt
    │   ├── KeychainSection.kt
    │   ├── PortForwardingSection.kt
    │   ├── SnippetsSection.kt
    │   └── KnownHostsAndLogsSection.kt
    ├── terminal/                # Fullscreen Canvas terminal & Connections workspace
    │   ├── TerminalWorkspaceScreen.kt
    │   ├── TerminalWorkspaceCards.kt
    │   ├── TerminalSurfaceView.kt
    │   ├── TerminalCanvasView.kt
    │   ├── TerminalGlyphPainter.kt
    │   └── ExtraKeyboardBar.kt
    ├── sftp/                    # Dual-pane local/remote file manager & transfer queue sheets
    ├── monitor/                 # Server Monitor dashboard & host detail tabs (Overview/Docker/Proc/Svc/Logs)
    └── settings/                # Settings, Backup & Restore hub, About & Updates
```

## Architecture Principles

1. **Unidirectional Data Flow (UDF):** Repositories and delegates expose immutable `StateFlow` snapshots. UI composables render state and invoke callbacks upward — never touching Room, JSch, or Keystore directly.
2. **Delegate Pattern for Session Subsystems:** `TerminalSessionManager` stays focused on terminal tabs, interactive prompt serialization, and network-change reconnects. SFTP (`SftpSessionDelegate`), tunnels (`TunnelSessionDelegate`), and multi-host execution (`MultiHostExecDelegate`) live in dedicated delegates.
3. **Centralized Wiring via `AppContainer`:** Dependencies are created lazily in `di/AppContainer.kt` and passed into `TermiVaultViewModel`. New feature ViewModels should take dependencies from `AppContainer` rather than calling `AppDatabase.getInstance(...)` directly.
4. **Small, Focused Files:** Target **200–500 lines** per new file. Split screens by section/component/dialog within the same package so imports stay clean and edits remain localized.
5. **Fast Verification:** Keep parsers, crypto helpers, and VT/emulator logic free of UI dependencies so Robolectric/JVM unit tests stay fast.

## Hard Project Invariants

Do **not** break these rules during future refactors or feature work:

- **Full Local File Manager Access:** Keep `MANAGE_EXTERNAL_STORAGE` in `AndroidManifest.xml` and `LocalWorkspaceManager` intact.
- **Database Schema Safety:** `AppDatabase` has `exportSchema = true` with versioned JSON snapshots under `app/schemas/com.termiusx.data.local.AppDatabase/`. Every schema bump **must** add a real `Migration` and a migration test in `SecurityAndReliabilityAuditTest.kt`.
- **Package & Namespace:** Always use `com.termiusx` across source, tests, schemas, ProGuard rules, and `shortcuts.xml`.
- **Build & Signing Safety:** Never modify `signingConfigs`, `buildTypes` signing assignments, `debug.keystore`, or SDK levels (`minSdk = 24`, `targetSdk = 36`, `compileSdk = 36`).
- **Accessibility & Testing Hooks:** Preserve `Modifier.testTag(...)`, `contentDescription`, `48.dp` minimum touch targets, and `MaterialTheme.colorScheme` tokens (no hardcoded hex strings in Composables).
- **Security Baselines:**
  - Never embed sudo passwords in remote shell argv (pipe via stdin).
  - Restrict OSC 8 clickable links to safe `http`/`https` URLs.
  - Validate SFTP recursive download paths against canonical root containment.
  - Keep non-loopback SOCKS5 warning visible in Port Forwarding cards and editor.
  - Never commit or hardcode tokens/API keys.

## Build & Verification Commands

- Compile check: `./gradlew :app:compileDebugKotlin --no-daemon`
- Run all unit & Robolectric tests: `./gradlew :app:testDebugUnitTest --no-daemon`
- Android Lint: `./gradlew :app:lintDebug --no-daemon`

## When Adding a New Feature

1. Put Room entities/DAOs in `data/local/` (+ migration + exported schema) or prefs in `data/preferences/`.
2. Expose repository methods in `data/repository/` (and register shared singletons in `di/AppContainer.kt`).
3. Put protocol/network/background logic in `ssh/`, `monitor/`, or a new delegate in `terminal/`.
4. Put Compose UI in the matching `ui/<feature>/` package as small, focused files using `MaterialTheme.colorScheme` and `testTag`s.
5. Add unit/Robolectric tests under `app/src/test/java/com/termiusx/`.
