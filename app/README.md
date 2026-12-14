# LDAC Auto Setter

Lightweight Android 13+ background utility that automatically applies custom LDAC codec profiles (sample rate, bit depth, and bitrate) upon Bluetooth A2DP connection for specific paired devices.

## Features
* **Zero Background Drain:** Uses a system `BroadcastReceiver` (`ACTION_CONNECTION_STATE_CHANGED`) instead of a persistent foreground service. When toggled off, the receiver component is disabled at the OS level.
* **Per-Device Profiles:** Stores individual device rules by MAC address (`SharedPreferences` + JSON). Unlisted devices fall back to default Android A2DP negotiation.
* **Instant Preset Switching:**
  * `48 kHz / 24-bit @ 606 kbps` (Connection / Balanced)
  * `48 kHz / 24-bit @ 909 kbps` (Quality — ideal for 48 kHz DSP chains & pre-resampled audio)
  * `96 kHz / 24-bit @ 990 kbps` (Max Quality — native Hi-Res)

## Setup & Permissions (Android 13+)
1. Grant **Nearby devices** (`BLUETOOTH_CONNECT`) permission on first launch.
2. *(Optional, via ADB/Root)* Whitelist the package from Doze battery optimizations and allow hidden API reflection if restricted by ROM:
   ```bash
   dumpsys deviceidle whitelist +com.local.ldacsetter
   settings put global hidden_api_policy 1
   ```

## Tech Stack
* Kotlin, Material 3 (Dark UI)
* Android SDK 33 (`BluetoothCodecConfig.Builder` + A2DP reflection)
