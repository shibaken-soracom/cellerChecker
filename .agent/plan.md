# Project Plan

I want to create an app that periodically records location information, signal strength, and the current LTE session status and saves them to a CSV log.

## Project Brief

# Project Brief: CellerChecker

## Features
- **Background Data Collection Service**:
 A persistent service that periodically records GPS location, LTE signal strength (RSRP, RSRQ), and session status even when the app is in the background.
- **Real-Time Monitoring Dashboard**: A Material 3 dashboard displaying current network metrics, connection status, and coordinates in an energetic, easy-to-read
 interface.
- **CSV Log Management**: Automatically generates and appends data to a local CSV file, allowing users to export or share their cellular performance logs.
- **Dynamic Permission Handling**: A streamlined onboarding flow to manage essential sensitive permissions, including fine location and telephony state access.

## High-Level Technical Stack
- **
Kotlin**: The primary programming language for modern Android development.
- **Jetpack Compose**: For building a responsive, Material 3-compliant user interface with edge-to-edge support.
- **Kotlin Coroutines & Flow**: To handle periodic background sampling and asynchronous data streaming without blocking the UI.
- **K
SP (Kotlin Symbol Processing)**: For efficient code generation (used by Room and Moshi).
- **Fused Location Provider & TelephonyManager**: Core Android APIs for fetching high-accuracy location and detailed cellular network statistics.
- **WorkManager**: To ensure reliable periodic logging and maintenance tasks.

## Implementation Steps
**Total Duration:** 29m 44s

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
Key actions:
- Dashboard UI: Created a vibrant M3 dashboard with real-time RSRP, RSRQ, status, and GPS data.
- Signal Quality: Added color-coded visual cues for signal metrics (Green, Orange, Red).
- Log Management: Implemented a logs view and a "Share" feature using FileProvider for CSV export.
- Navigation: Added a Bottom Navigation bar to switch between the Monitor and Logs views.
- Architecture: Introduced TrackingRepository to bridge TrackingService and DashboardViewModel.
- Security: Configured FileProvider and file_paths.xml for secure log sharing.
- Build: Verified build and stability.
- **Acceptance Criteria:**
  - Real-time dashboard updates with live network and GPS data
  - Energetic and easy-to-read M3 interface
  - Log export functionality (sharing the CSV) works correctly
  - Build pass and app does not crash
- **Duration:** 2m 40s

### Task_4_Run_And_Verify: Finalize the application by adding an adaptive app icon matching the 'CellerChecker' function. Conduct comprehensive verification for stability and requirement alignment. Instruct the critic_agent to verify application stability (no crashes), confirm alignment with user requirements, and report any critical UI issues.
- **Status:** IN_PROGRESS
- **Acceptance Criteria:**
  - Adaptive app icon implemented
  - Build pass and app does not crash
  - All existing tests pass
  - Verified background logging persistence
  - Final stability check completed by critic_agent
- **StartTime:** 2026-03-12 04:18:05 JST

