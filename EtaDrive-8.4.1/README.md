# EtaDrive 8.4.1 Offline  |  Two Android controllers

Android 8.4.1 requests high-priority BLE and reduces redraws. Close previous apps before connecting. Existing 8.4 firmware stays unchanged. Hardware latency has not been measured.
Update BOTH ESP boards to 8.4. Each sketch is self-contained. Open Live Data while stopped to see the other board’s acceleration, gyro, MPU chip temperature, wheel pulses and reported PWM. No return wire means no UNO distance or PWM. Do not connect D1 directly.
This build installs alongside 8.3. Close the older app. Use TX2 GPIO17 (WROOM) or GPIO18 (S3) to UNO A0 with common ground. Leave A1 and D1 disconnected for one-way mode. TRIG goes to A2, ECHO to A3. The UNO still stops locally. Without D1 feedback, phone range, confirmed output and calibrated TTC are unavailable. To clear a lock, release the control, allow two valid readings of at least 30 cm, tap STOP and press again. At 29 cm a blocked car remains blocked.
Install the matching Offline APK on each Android 12+ phone. Close any other controller before connecting. No login, internet permission or cloud uploads.

| Board on the car | App | ESP sketch folder | Arduino IDE board |
| --- | --- | --- | --- |
| ESP32-S3 | EtaDrive S3, cyan S3 icon | EtaDrive_S3_Link | ESP32S3 Dev Module |
| Classic ESP32-WROOM-32 | EtaDrive ESP32, amber 32 icon | EtaDrive_ESP32_WROOM | ESP32 Dev Module, PSRAM off |

Use one ESP board and one UNO per car. Use the WROOM mapping only on classic boards with GPIO16 and GPIO17 available. Boards with wired PSRAM, including WROVER, or S2 and C3 boards require different firmware.

## Set up V2V

Use the existing 8.1 V2V firmware or the included sketches. The remote row shows speed, front ultrasonic range, remaining distance to the crossing and estimated time until simultaneous occupancy. TTC assumes constant speed and overlapping occupancy intervals. A dash means unavailable or no predicted overlap. A STOP warning includes a timing margin and may appear without a TTC. These warnings are advisory only.
## Closed miniature track only

1. Bench test with wheels lifted as described below. Verify both encoders register pulses and then settle at zero. Initial waiting for pulses is unknown. Establish valid UNO feedback on both cars. Place the cars on straight crossing lanes with their fronts 200 cm before the entry to a 50 cm conflict zone including vehicle clearance. Keep both stopped for two seconds.
2. Send uppercase C in each ESP Serial Monitor at 115200 and verify Track zero set on both. Use battery powered rigs after calibration only if disconnecting USB does not reset them. A reset loses calibration. Recalibrate after any repositioning, turns, reverse, noisy counts or loss of UNO feedback. Only drive straight forward within the marked approaches. Do not move a car by hand during a run.
3. Check the V2V strip. Live data opens peer acceleration (including gravity) and range details and stops the local car. Peer front range measures a reflecting object. It cannot identify the other car. Remaining distance is estimated from 20 slots and 65 mm tyres in 500 ms samples. It cannot establish side-by-side position. Adjust START and ZONE in V2V.java and rebuild both apps for a different course.
4. Grey means unavailable. Orange means approach or caution. Red means local stop or predicted overlap within 3 seconds with 0.8 s margin. Green requires clear front reports and valid track estimates. Warnings are advisory and run on the phone. Only the original local protections command a stop. Do not rely on the display to prevent contact. Wheel slip, missing pulses, packet timing and speed changes affect predictions. Test with motors disconnected first.
5. ESP-NOW broadcasts signed telemetry on channel 6 at a target 10 Hz. The BLE link alternates local and peer snapshots roughly every 150 ms. A 500 ms timeout invalidates old data. Test by powering down the peer with the cars stationary. Confirm the dashboard loses peer values. No internet is required for this check. Broadcasts are readable and shared prototype keys are included in source. Keep this bundle private.

## Set up the supplied firmware

1. Disconnect the motor battery and unplug the signal wires between the boards. Use USB to upload **EtaDrive_UNO_A0** to the classic Arduino UNO R3 (ATmega328P). The bundled SoftwareSerial library is for the UNO only. Use an L293D V1 shield with a 74HC595, M1 and M2 on the left and M3 and M4 on the right.
2. Upload only the matching ESP sketch with the Espressif Arduino core 3.3.7. Use Huge APP (3 MB, no OTA) on boards with at least 4 MB flash. Open Serial Monitor at 115200 baud. Turn off power before making the following connections.
3. Connect the signals in this table. Keep HC-SR04 ECHO on the 5 V UNO. ESP inputs require 3.3 V logic.

| Signal | ESP32-S3 | Regular ESP32-WROOM |
| --- | --- | --- |
| Command to UNO A0, 9600 baud | GPIO18 | GPIO17 / TX2 |
| Shared reference | GND to UNO GND | GND to UNO GND |
| Optional feedback from UNO D1/TX through divider, 115200 baud | GPIO16 | GPIO16 / RX2 |
| Encoder DO with 3.3 V logic | GPIO12 | GPIO5 / D5 |
| MPU6050 SDA / SCL with 3.3 V pull-ups | GPIO8 / GPIO9 | GPIO21 / GPIO22 |
| Normally open stop button to GND | GPIO7 | GPIO19 |
| 3.3 V-compatible active buzzer driver signal | GPIO6 | GPIO18 |

For the UNO HC-SR04 use **5V to VCC, GND to GND, A2 to TRIG, A3 to ECHO**. Leave A1 open on this UNO sketch. Use a suitable driver for a bare buzzer. On classic ESP32 boards GPIO5 is a boot strap. If startup fails, power off and check with the encoder disconnected.

**To see front distance and left/right motor duty**, connect UNO D1/TX to one end of a 2.2 kΩ resistor. Connect its other end to GPIO16 on the ESP. Connect a 3.3 kΩ resistor from the same GPIO16 junction to common GND. This drops a 5 V signal to about 3 V. Never connect D1 directly to GPIO16. A0 only receives movement commands. Without D1 feedback the UNO still checks for obstacles locally, and unavailable values show dashes or UNKNOWN.

## First check with motor power off

- Supply the controller boards via USB. Keep the motor battery disconnected. Avoid feeding a development board from a raw 18650 cell.
- Open the app, turn on Bluetooth, tap **Connect**, and allow Nearby devices.  Keep the other app closed during this check.
- Aim the ultrasonic sensor at a broad flat book 40–50 cm away. The UNO monitor should report UART ACTIVE and a clear range. If ECHO is already high before a trigger, check the A2/A3 connections, 5 V supply, ground and sensor. No echo, an invalid range or a stale reading locks every direction.
- Hold Forward, then release. Expect RX=F, OUT=F and both PWM values 250, followed by S and zero. Drag the wheel left to switch off the left pair, right to switch off the right pair. Hold one control at a time. Release stops drive power.
- With motor power still disconnected, move the book to 15–20 cm. The UNO should stop drive output at 25 cm or less. Remove the book and release the control. Two clear readings of at least 30 cm and a fresh press are required. Verify the physical stop button, STOP and BLE disconnect too. Release a pressed switch before clearing the latch.
- First powered check with wheels raised, hair and hands away. Use a separate motor supply matched to the shield and motors and follow the shield maker's power jumper instructions. The vehicle can coast after a stop. The front ultrasonic sensor cannot watch the rear or sides. Use only on a small supervised model.

## Read the instruments

**Driving screen** shows wheel RPM, speed in km/h, front distance in cm, path state, UNO direction, both PWM values and the MPU6050 chip temperature. PWM 250/255 is motor duty. RPM measures one wheel with 20 slots. Speed is calculated for a 65 mm tyre and can differ from road speed if the wheel slips. A single encoder cannot measure all four wheels.

**Live data** sends Stop and opens a scrollable panel. It keeps the last driving sample, acceleration and gyro X/Y/Z, chip temperature, pulse and noise counts, sampling duration, button, latch, buzzer, Bluetooth and UART status, command acknowledgements, return age and pin hints. The 30-second plots use independent vertical scales. Gaps mean unavailable readings. A quiet wheel shows 0 only after a valid reading. Zero count only resets the app's displayed counter.


## Rebuild and verify

The APKs are ready to install. For development, open the Android folder in Android Studio with JDK 17 and Android SDK 36. Gradle has two product flavors. In Windows PowerShell from the Android folder run

```powershell
.\gradlew.bat :app:assembleS3Debug :app:assembleWroomDebug
```

Local debug builds have their own signing certificate. Keep this prototype private. The source and APKs contain a shared BLE control key for compatibility with earlier boards. The APK signing key is excluded. Use individual pairing credentials before distributing to others.

Run bash tests/run.sh from this folder with a JDK, Python 3, g++ and OpenSSL development headers installed. The host tests use simulated peripherals. Compilation and signature checks do not test your phone, motors, physical wiring or online user sign-in.
The legacy SQL schema is a test fixture only. No database setup is required.
