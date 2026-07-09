# Project Plan

CellularChecker: A cellular signal and location logging app. Extend it to capture detailed LTE metrics: CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, SNR, CQI, TA. Add log clearing functionality.

## Project Brief

# Project Brief: CellularChecker

## Features
- **Advanced LTE Metric Capture**: Periodically logs high-granularity cellular data including Cell Identity (CI), eNodeB (eNB), Cell ID (CID), TAC, PCI, Bandwidth (BW), EARFCN, and signal quality metrics (RSSI, RSRP, RSRQ, SNR, CQI, TA).
- **Persistent Background Monitoring**: A background service that ensures continuous recording of location and network metrics even when the device is locked or the app is not in the foreground.
- **Real-Time Data Dashboard**: A Material 3 dashboard displaying a live feed of current coordinates, signal strength, and network identifiers in a vibrant, easy-to-read layout.
- **Log Management & CSV Export**: Automatically maintains a structured CSV log with the required header format (`timestamp,latitude,longitude...`) and provides a "Clear Logs" feature to reset existing data.

## High-Level Technical Stack
- **Kotlin**: The core language for modern, safe Android development.
- **Jetpack Compose**: For a declarative Material 3 UI with full edge-to-edge support.
- **Kotlin Coroutines & Flow**: To handle asynchronous background sampling and real-time UI updates efficiently.
- **KSP (Kotlin Symbol Processing)**: For optimized code generation.
- **TelephonyManager & Fused Location Provider**: Key Android APIs for extracting detailed LTE network statistics and precise GPS coordinates.
- **WorkManager**: To manage periodic logging tasks and ensure reliability across system reboots.

## Implementation Steps
**Total Duration:** 36m 26s

### Task_1_Setup_Permissions_Theme: Configure AndroidManifest with permissions (ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, ACCESS_BACKGROUND_LOCATION, READ_PHONE_STATE, POST_NOTIFICATIONS, FOREGROUND_SERVICE). Implement an energetic M3 theme with edge-to-edge support and a permission onboarding flow using Accompanist Permissions.
- **Status:** COMPLETED
- **Updates:** Successfully configured Task_1_Setup_Permissions_Theme for CellularChecker.
- **Acceptance Criteria:**
  - Permissions correctly declared in AndroidManifest.xml
  - M3 color scheme and theme implemented
  - Onboarding screen handles permission requests correctly
  - Edge-to-edge display enabled
- **Duration:** 25m 2s

### Task_2_Data_Collection_Engine: Implement the core data collection logic using TelephonyManager for LTE metrics (RSRP, RSRQ, Session Status) and FusedLocationProvider for GPS coordinates. Create a Foreground Service that periodically samples these metrics and appends them to a local CSV file.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_2_Data_Collection_Engine for CellularChecker.
- **Acceptance Criteria:**
  - TelephonyManager accurately fetches signal strength and session status
  - FusedLocationProvider fetches high-accuracy location
  - Foreground Service runs persistently with a notification
  - CSV file is correctly formatted and data is appended periodically
- **Duration:** 2m 2s

### Task_3_Dashboard_And_Logs: Design and build the Jetpack Compose dashboard for real-time monitoring of signal and location data. Implement log management features, including a view to see recorded entries and a mechanism to export/share the CSV file.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_3_Dashboard_And_Logs for CellularChecker.
- **Acceptance Criteria:**
  - Real-time dashboard updates with live network and GPS data
  - Energetic and easy-to-read M3 interface
  - Log export functionality (sharing the CSV) works correctly
  - Build pass and app does not crash
- **Duration:** 2m 40s

### Task_5_Extend_LTE_Metrics: Extend the data collection engine and dashboard to capture and display detailed LTE metrics: CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, SNR, CQI, and TA. Update the TelephonyManager logic and CSV export format to include these parameters.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_5_Extend_LTE_Metrics for CellularChecker.
- **Acceptance Criteria:**
  - CI, eNB, CID, TAC, PCI, BW, EARFCN, RSSI, SNR, CQI, TA correctly captured via TelephonyManager
  - Dashboard UI updated to display all new LTE metrics
  - CSV log format updated with additional columns for comprehensive data
  - Build pass and app does not crash
- **Duration:** 3m 27s

### Task_4_Run_And_Verify: Finalize the application by adding an adaptive app icon matching the 'CellularChecker' function. Conduct comprehensive verification for stability and requirement alignment. Instruct the critic_agent to verify application stability (no crashes), confirm alignment with user requirements, and report any critical UI issues.
- **Status:** COMPLETED
- **Updates:** Successfully finalized Task_4_Run_And_Verify for CellularChecker.
- **Acceptance Criteria:**
  - Adaptive app icon implemented
  - Build pass and app does not crash
  - All existing tests pass
  - Verified background logging persistence and accurate metric capture
  - Final stability check completed by critic_agent
- **Duration:** 1m 12s

### Task_6_Clear_Logs: Implement the 'Clear Logs' functionality. Add a button or menu action to the UI that allows users to delete the recorded CSV data. Ensure the UI updates immediately to reflect the cleared state.
- **Status:** COMPLETED
- **Updates:** Successfully implemented Task_6_Clear_Logs for CellularChecker.
Key actions:
- Clear Logs Logic: Updated CSVLogger with a clearLogs() method that truncates the CSV file while preserving the 17-column header.
- ViewModel: Added clearLogs(context) to DashboardViewModel to execute the clearing operation and refresh the UI state.
- UI Update: Replaced the "Refresh" button in the Logs tab with a "Clear" action (DeleteSweep icon).
- User Confirmation: Implemented an AlertDialog to confirm log deletion before executing.
- Empty State: Updated the Logs view to show a "No logs recorded yet" message after clearing.
- Build: Verified build and functional performance. New logs continue to append correctly after clearing.
- **Acceptance Criteria:**
  - Action to clear logs is implemented in the UI
  - Executing 'Clear Logs' deletes or empties the local CSV file
  - Dashboard or log view updates to show no data after clearing
  - Build pass and app does not crash
- **Duration:** 2m 3s

### Task_7_Final_Run_And_Verify: Conduct a final end-to-end verification of the updated application, including the new clear logs feature and extended LTE metrics. Instruct the critic_agent to verify application stability (no crashes), confirm alignment with user requirements, and report any critical UI issues.
- **Status:** IN_PROGRESS
- **Acceptance Criteria:**
  - All LTE metrics (CI, eNB, etc.) are correctly logged and displayed
  - Log clearing works reliably without side effects
  - Background service remains stable
  - Build pass and app does not crash
  - Final stability check completed by critic_agent
- **StartTime:** 2026-03-12 04:57:20 JST

