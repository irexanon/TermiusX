# TermiusX

Native Android SSH, SFTP, and local terminal client built with Kotlin, Jetpack Compose, and Material 3.

## Features

- **SSH & Local Shell**: Multi-tabbed SSH2 (via JSch) and local Android shell sessions with VT/ANSI terminal emulation, extra key toolbar, command history, and snippets.
- **64 Terminal Color Schemes**: Built-in Termius-inspired dark/light themes, 2-column theme picker, and live font-size controls (12sp default).
- **SFTP Client**: Browse remote directories, upload/download files, edit text files, rename, delete, and update permissions.
- **Port Forwarding & Keychain**: Manage SSH keys (Ed25519/RSA/ECDSA), local/remote/dynamic tunnels, known hosts, and encrypted local backups (`.tvault`).
- **Biometric Lock & Screen Privacy**: Optional biometric/device lock and screenshot protection.

## Release APK & Signing

`.github/workflows/release.yml` automatically runs unit tests, builds `app-release.apk`, and attaches `TermiusX-release.apk` to both Workflow Artifacts and GitHub Releases.

For consistent production signing across releases, configure these GitHub Actions repository secrets (if omitted, CI generates an ephemeral `upload` keystore for the build):

- `ANDROID_KEYSTORE_BASE64`: Base64-encoded JKS upload keystore (`upload` alias)
- `KEYSTORE_STORE_PASSWORD`: Keystore password
- `KEYSTORE_KEY_PASSWORD`: Key password
