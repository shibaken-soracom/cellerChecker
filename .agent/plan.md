# Project Plan

CellerChecker: A cellular signal and location logging app. Extend it to capture detailed LTE metrics: CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, SNR, CQI, TA.

## Project Brief

# Project Brief: CellerChecker

## Features
- **Comprehensive LTE Metric Capture**: Periodically monitors and logs a wide array of cellular parameters including Cell Identity (CI), eNodeB (eNB), Cell ID (CID), Tracking Area Code (TAC), Physical Cell ID (PCI), Bandwidth (BW), EARFCN, and signal quality metrics (RSSI, SNR, CQI, TA, RSRP, and RSRQ).
- **Persistent Background Logging**: A specialized service that continues to record location coordinates and cellular signal data even while the app is in the background or the device is locked.
- **Real-Time Signal Dashboard**: A high-vibrancy Material 3 dashboard that provides a live view of current network metrics, connection status, and GPS coordinates.
- **Automated CSV Export**: Records all captured data points with timestamps into a structured CSV file for easy retrieval and external analysis.

## High-Level Technical Stack
- **Kotlin**: The core programming language for the application.
- **Jetpack Compose**: Used to build the modern, Material 3-compliant user interface.
- **Kotlin Coroutines & Flow**: For managing periodic background sampling and reactive UI state updates.
- **KSP (Kotlin Symbol Processing)**: For high-performance code generation.
- **TelephonyManager & Fused Location Provider**: Key Android APIs used to extract low-level LTE metrics and accurate location data.
- **WorkManager**: To ensure reliable data logging tasks and periodic cleanup.

## Implementation Steps
**Total Duration:** 34m 23s

### Task_1_Setup_Permissions_Theme: Configure AndroidManifest with permissions (ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION, READ_PHONE_STATE, POST_NOTIFICATIONS, FOREGROUND_SERVICE). Implement an energetic M3 theme with edge-to-edge support and a permission onboarding flow using Accompanist Permissions.
- **Status:** COMPLETED
- **Updates:** Successfully configured Task_1_Setup_Permissions_Theme for CellerChecker.
- **Acceptance Criteria:**
  - Permissions correctly declared in AndroidManifest.xml
  - M3 color scheme and theme implemented
  - Onboarding screen handles permission requests correctly
  - Edge-to-edge display enabled
- **Duration:** 25m 2s

### Task_2_Data_Collection_Engine: Implement the core data collection logic using TelephonyManager for LTE metrics (RSRP, RSRQ, Session Status) and FusedLocationProvider for GPS coordinates. Create a Foreground Service that periodically samples these metrics and appends them to a local CSV file.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_2_Data_Collection_Engine for CellerChecker.
- **Acceptance Criteria:**
  - TelephonyManager accurately fetches signal strength and session status
  - FusedLocationProvider fetches high-accuracy location
  - Foreground Service runs persistently with a notification
  - CSV file is correctly formatted and data is appended periodically
- **Duration:** 2m 2s

### Task_3_Dashboard_And_Logs: Design and build the Jetpack Compose dashboard for real-time monitoring of signal and location data. Implement log management features, including a view to see recorded entries and a mechanism to export/share the CSV file.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_3_Dashboard_And_Logs for CellerChecker.
- **Acceptance Criteria:**
  - Real-time dashboard updates with live network and GPS data
  - Energetic and easy-to-read M3 interface
  - Log export functionality (sharing the CSV) works correctly
  - Build pass and app does not crash
- **Duration:** 2m 40s

### Task_5_Extend_LTE_Metrics: Extend the data collection engine and dashboard to capture and display detailed LTE metrics: CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, SNR, CQI, and TA. Update the TelephonyManager logic and CSV export format to include these parameters.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_5_Extend_LTE_Metrics for CellerChecker.
- **Acceptance Criteria:**
  - CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, SNR, CQI, TA correctly captured via TelephonyManager
  - Dashboard UI updated to display all new LTE metrics
  - CSV log format updated with additional columns for comprehensive data
  - Build pass and app does not crash
- **Duration:** 3m 27s

### Task_4_Run_And_Verify: Finalize the application by adding an adaptive app icon matching the 'CellerChecker' function. Conduct comprehensive verification for stability and requirement alignment. Instruct the critic_agent to verify application stability (no crashes), confirm alignment with user requirements, and report any critical UI issues.
- **Status:** COMPLETED
- **Updates:** Successfully finalized Task_4_Run_And_Verify for CellerChecker.
Key actions:
- Adaptive App Icon: Verified and updated the adaptive app icon with brand-consistent colors.
- Metric Verification: Confirmed that all 17 metrics (CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, RSRP, RSRQ, SNR, CQI, TA, Latitude, Longitude, Status, and Timestamp) are captured, logged, and displayed.
- Dashboard: Verified the UI layout with logical sections for Identifiers, Signal Quality, and Frequency/Bandwidth.
- CSV Logger: Confirmed the 17-column CSV format and header alignment.
- Code Cleanup: Removed debug logs and placeholder strings.
- Build & Stability: Verified build pass with targetSdk 35 and background service lifecycle.
- **Acceptance Criteria:**
  - Adaptive app icon implemented
  - Build pass and app does not crash
  - All existing tests pass
  - Verified background logging persistence and accurate metric capture
  - Final stability check completed by critic_agent
- **Duration:** 1m 12s

