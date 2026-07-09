# CellularChecker

Android app that logs cellular signal metrics (LTE / 5G NR) together with GPS location, for field surveys of mobile network coverage and quality. Runs as a foreground service, samples every 30 seconds plus on network events, and appends everything to CSV files on the device.

## Features

- **Real-time dashboard** — serving cell identity (CI / eNB / gNB, TAC, PCI), signal metrics (RSSI, RSRP, RSRQ, SNR, CQI, TA), band/bandwidth derived from EARFCN, network type (LTE / 5G NSA / 5G SA), and connectivity check via ping.
- **Periodic + event-driven logging** — a row every 30 s, plus immediate rows on cell change or service-state change (3 s debounce). Each row carries a `trigger` column (`periodic` / `cell_change` / `service_change`).
- **Neighbor cell logging** — visible neighbor cells are written to a separate `neighbor_cells.csv`, stamped with the same timestamp/location as the serving-cell row.
- **Map view** — logged points plotted on a map, color-coded by signal strength.
- **Export / share** — CSV, GeoJSON, and KML export with datetime-prefixed filenames, shared via the Android share sheet.
- **SORACOM Unified Endpoint upload** — optionally mirrors every logged row to the [SORACOM Unified Endpoint](https://users.soracom.io/ja-jp/docs/unified-endpoint/) (`uni.soracom.io`) so data can flow into Harvest, Funnel, etc. The app probes the SORACOM metadata endpoint over the cellular network to detect whether the active line is SORACOM Air, and enables the toggle only on an Air connection. Failed sends are queued and retried in order.

## Requirements

- Android 10 (API 29) or later
- Permissions: fine/coarse location, background location, `READ_PHONE_STATE`, notifications (Android 13+)
- For the Unified Endpoint upload: a SORACOM Air SIM with the Unified Endpoint configured for the SIM group

## Build & run

Built with Kotlin, Jetpack Compose (Material3), and Gradle.

```powershell
.\gradlew.bat assembleDebug            # build debug APK
.\gradlew.bat installDebug             # build + install to a connected device
.\gradlew.bat test                     # JVM unit tests
.\gradlew.bat lint                     # Android lint
```

On first launch the onboarding flow requests the required permissions (foreground first, then background location). Tracking is started and stopped manually from the dashboard.

## Data format

Log files are written to the app's external files directory (`Android/data/com.example.cellularchecker/files/`).

`cell_logs.csv` columns:

```
timestamp, latitude, longitude, carrier, ci, enb, cid, tac, pci, bw, earfcn,
rssi, rsrp, rsrq, snr, cqi, ta, ping_status, ping_rtt, status, network_type,
nci, gnb, trigger
```

Unavailable values (reported as `Int.MAX_VALUE` by the platform) are recorded as empty fields.

## Architecture

No DI framework — a singleton repository connects the service and the UI:

```
TrackingService (foreground service, writer)
      │  TelephonyCallback + 30 s collection loop (GPS, ping, cell info)
      ▼
TrackingRepository (object, StateFlow)      CSVLogger ──► cell_logs.csv / neighbor_cells.csv
      │                                          │
      ▼                                          ▼
DashboardViewModel ──► DashboardScreen      UnifiedEndpointSender ──► uni.soracom.io (optional)
```

- `service/TrackingService.kt` — foreground service; registers a `TelephonyCallback` (API 31+, with `PhoneStateListener` fallback) for live updates and runs the periodic collection loop.
- `data/network/CellularNetworkMonitor.kt` — binds a probe to the cellular network and checks the SORACOM metadata endpoint to classify the line as Air / not Air.
- `data/network/UnifiedEndpointSender.kt` — ordered send queue with retry for the Unified Endpoint.
- `data/settings/SettingsRepository.kt` — DataStore-backed persistence for the upload toggle.
- `util/EarfcnBandTable.kt` — EARFCN → band conversion.

## License

MIT License — see [LICENSE](LICENSE) for details. Free to use, modify, and distribute for personal or commercial purposes, provided "as is" without warranty.
