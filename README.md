# Smart Home Automation with Voice Control (Android App)

This is a complete, working Android application in Kotlin for a B.Tech ECE minor project: **"Smart Home Automation with Voice Control"**.

The application communicates over MQTT with an ESP32 micro-controller controlling 4 relay loads. Speech recognition on the phone converts spoken voice commands into structured actions published to a public MQTT broker.

---

## 📡 MQTT Configuration (Fixed Specs)

* **Broker**: `test.mosquitto.org`
* **Port**: `1883` (No TLS, No Auth)
* **Topic Prefix**: `home/tushar-bpit-xxaa`

| Topic | Description | Direction |
| :--- | :--- | :--- |
| `home/tushar-bpit-xxaa/cmd` | App publishes commands to ESP32 | App ➔ ESP32 |
| `home/tushar-bpit-xxaa/state` | ESP32 publishes retained status | ESP32 ➔ App |
| `home/tushar-bpit-xxaa/status` | ESP32 Last Will & Testament (`online` / `offline`) | ESP32 ➔ App |

---

## 🔑 Key Features & Architecture

### 1. State Ownership & 3-Second Rule
- **The ESP32 owns the state; the app only displays it.**
- Tapping a toggle or issuing a voice command publishes the command to MQTT without optimistic UI updates.
- The UI toggle updates only when a `state` payload confirms the relay position.
- If no response arrives within **3 seconds**, the app reverts/maintains the last confirmed state and alerts: *"No response from device"*.
- When device status is `offline`, the entire control panel is disabled with a visible offline warning.

### 2. Speech Recognition & Command Parser
- Direct `android.speech.SpeechRecognizer` with `RecognitionListener` (no intrusive Google UI dialog).
- Evaluates up to 5 N-best transcriptions against `CommandParser`.
- Synonym dictionary + Levenshtein fuzzy matching ($\le 2$) for natural Hindi/English phrases (*"turn on lights"*, *"pankha bandh"*, *"fen on"*, *"mains off"*).
- Safety check: Off-words are matched before on-words to prevent the *"turn off contains on"* trap.

### 3. HiveMQ MQTT Client (Java)
- High-performance, non-blocking HiveMQ MQTT Client (`com.hivemq:hivemq-mqtt-client:1.3.3`).
- Automatic reconnect on network changes.
- Unique client ID generation (`auto-home-android-<UUID>`) to prevent broker disconnect loops.
- Live traffic log showing the last 20 MQTT messages (sent/received) with timestamps.

---

## 🛠️ Build & Run Instructions

### Prerequisites
- **Android Studio** Ladybug or newer
- **JDK 17**
- Android Device / Emulator running **Android 8.0 (API 26)** or higher

### Steps to Build
1. Clone / Open this project in Android Studio.
2. Run Gradle Sync:
   ```bash
   ./gradlew sync
   ```
3. Run Unit Tests:
   ```bash
   ./gradlew :app:test
   ```
4. Build APK / Deploy:
   ```bash
   ./gradlew :app:assembleDebug
   ```
5. Grant Microphone (`RECORD_AUDIO`) permission when prompted on device startup.

---

## 🧪 Running Unit Tests

To run the complete test suite covering phrase parsing, fuzzy matching, and edge case safety:
```bash
./gradlew :app:testDebugUnitTest
```
Unit tests are located in `app/src/test/java/com/example/auto_home/CommandParserTest.kt`.
