# BT Bridge

A lightweight Android bridge for sending text commands and messages between two or more paired Android devices over Bluetooth Classic (RFCOMM) — using standard Android Intents.

Built primarily for automation tools like **Tasker**, **Automate** or **MacroDroid** in scenarios where devices are paired over Bluetooth but do **not** share a common Wi-Fi network or internet connection;
My personal usage: an Android smartphone communicating with an aftermarket Android Head Unit in a car.

---

## Why This Exists

Most cross-device automation tools rely on cloud relays (Join, Pushbullet) or local Wi-Fi (HTTP/MQTT). Existing Bluetooth plugins for automation apps are either abandoned, stuck on legacy Android APIs, or limited to BLE/microcontrollers.

**BT Bridge** solves this by doing one thing well:
* **No Wi-Fi, no cloud, no hotspot required** — uses Bluetooth Classic RFCOMM/SPP between already paired devices.
* **Universal Intent API** — works with Tasker, Automate, MacroDroid, Termux/ADB, or any custom app without relying on legacy plugin SDKs.
* **Single APK for all devices** — install the same app everywhere; any device can act as a sender, receiver, or both (two-way / multi-device setups).
* **Modern Android compatible** — built directly against modern Android permissions (`BLUETOOTH_CONNECT`, `FOREGROUND_SERVICE_CONNECTED_DEVICE`).
* **Minimal footprint** — pure Android SDK, no third-party UI frameworks. Sender-only devices do not even need a background service running.

---

## How It Works

* **Sender:** Triggered on demand via an explicit `BroadcastReceiver` using `goAsync()`. It opens a short-lived RFCOMM socket to the target device's MAC address, writes a UTF-8 newline-terminated payload, and immediately closes the connection.
* **Receiver:** Runs a lightweight `ForegroundService` (`connectedDevice`) listening on a shared RFCOMM UUID. Whenever a message arrives, it emits a system broadcast that automation apps can intercept natively.

---

## Setup

1. **Pair your devices** in the standard Android Bluetooth settings.
2. **Install the APK** on every device that will send or receive messages.
3. **Grant permissions:** Open the app once on each device and allow **Nearby devices** (`BLUETOOTH_CONNECT`).
4. **Configure Receiver device(s):**
    * Tap **Start** to launch the Bluetooth listener service. The app remembers this state and will automatically start the listener on subsequent launches.
    * *(Optional)* Check **Autostart on boot** to automatically start listening after a device reboot.
    * **Disable battery optimization (Doze)** for BT Bridge in Android system settings so the OS does not kill or freeze the listening socket in the background.
    * *(Tip)* The foreground service uses a low-priority notification channel. If you don't want to see the persistent notification at all, you can disable notifications for BT Bridge in Android's app settings — the service will continue running normally.

*(Note: Sender-only devices do not need the listener service enabled — granting `BLUETOOTH_CONNECT` once is enough.)*

---

## Usage (Intent API)

### 1. Sending a Message

Send an **explicit broadcast** to BT Bridge with the target device's Bluetooth MAC address and the message payload.

| Parameter | Value |
| :--- | :--- |
| **Action** | `com.pacjonek.btbridge.SEND_CMD` |
| **Package** | `com.pacjonek.btbridge` *(required)* |
| **Target** | Broadcast Receiver |
| **Extra: `receiver_mac`** | Target device's Bluetooth MAC address (e.g., `AA:BB:CC:DD:EE:FF`) |
| **Extra: `message`** | Plain text payload to send (single-line UTF-8 string) |

#### Tasker
Add action **System → Send Intent**:
* **Action:** `com.pacjonek.btbridge.SEND_CMD`
* **Extra:** `receiver_mac:AA:BB:CC:DD:EE:FF`
* **Extra:** `message:Hello world`
* **Package:** `com.pacjonek.btbridge`
* **Target:** `Broadcast Receiver`

#### Automate
Add block **Broadcast send**:
* **Package:** `com.pacjonek.btbridge`
* **Action:** `com.pacjonek.btbridge.SEND_CMD`
* **Extras:** `{"receiver_mac": "AA:BB:CC:DD:EE:FF", "message": "Hello world"}`

#### MacroDroid
Add action **Connectivity / System → Send Intent**:
* **Target:** `Broadcast`
* **Action:** `com.pacjonek.btbridge.SEND_CMD`
* **Package:** `com.pacjonek.btbridge`
* **Extras:**
    * `receiver_mac` (String): `AA:BB:CC:DD:EE:FF`
    * `message` (String): `Hello world`

#### Testing via ADB
```bash
adb shell am broadcast \
  -a com.pacjonek.btbridge.SEND_CMD \
  -p com.pacjonek.btbridge \
  --es receiver_mac "AA:BB:CC:DD:EE:FF" \
  --es message "Hello world"