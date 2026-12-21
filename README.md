# EtaDrive – Intelligent Vehicle Monitoring Android App

Developed by **Eta Helix** for the **TECHGIUM V2V** prototype.

## Overview
EtaDrive is a high-performance native Android application built with Kotlin and Jetpack Compose. It interfaces with ESP32-S3 and Arduino UNO hardware over Bluetooth Low Energy (BLE) to provide real-time telemetry, advanced safety alerts, prototype simulation, and cloud synchronization with Supabase backed by offline Room storage.

## Key Features
- **Porsche & Apple Inspired Automotive UI**: Dark black background (`#0A0A0C`) with electric-cyan accents (`#00F0FF`), circular digital speedometer, and RPM gauges.
- **ESP32-S3 BLE Connectivity**: Scans for EtaDrive hardware, parses telemetry packets, handles auto-reconnection, and includes a simulation mode for lab testing.
- **Live Sensor Dashboard**: Real-time monitoring of vehicle speed, wheel RPM, ultrasonic distance, MPU6050 accelerometer & gyroscope (X, Y, Z), Arduino & ESP32 connection status, emergency stop, encoder pulses, and measurement quality.
- **Supabase Cloud & Room Local Persistence**: Automatic background synchronization with Supabase PostgreSQL database, offline caching, and configurable upload interval (default 5s).
- **Interactive Prototype Simulation**: On-screen vehicle cockpit with steering wheel, throttle pedal, brake, gear selector, and directional blinkers.
- **Safety Alerts & Notifications**: Real-time notifications for obstacle detection, emergency stop triggers, and BLE disconnections.

## Configuration (.env)
Configure your `.env` file at root:
```env
SUPABASE_URL=https://bdmwcdokbptuohkccefe.supabase.co
SUPABASE_ANON_KEY=YOUR_PUBLISHABLE_KEY
```

## Build & APK Generation
Run Gradle build:
```bash
./gradlew assembleDebug
```
Output APK: `app/build/outputs/apk/debug/app-debug.apk`
