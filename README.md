# MediTrack AI

**Project by Vandhana .S**

**MediTrack AI** is an ESP32-based medical cold-chain / environment monitoring and door-security mini project paired with a Java Swing/Java2D desktop application.

## Features

- **Cinematic Startup & Sensor Diagnostics**
  - Opens on a black screen with motion effects (pulse waves, particles, and ECG trace)
  - Displays the **MEDI TRACK AI** project title followed by **Project by Vandhana .S**
  - Runs a 5-step hardware & sensor check (`ESP32 Link`, `DHT22`, `MQ Gas`, `Door Sensor`, `Green LED & Buzzer`) with an animated `0%–100%` loading bar
- **Live Monitoring Dashboard**
  - Real-time Temperature (°C), Humidity (%), Gas Level (ADC), and Door Guard (`0–10s` timer)
  - Visual GPIO output indicators for **Green LED (GPIO 2)** and **Buzzer Alarm (GPIO 18)**
  - **Live ESP32 Serial Mode** (115200 baud COM port reader on Windows) and **Interactive Simulator Mode**
  - Built-in 115200-baud serial monitor console

## Hardware Pinout (ESP32)

| Component | GPIO Pin | Mode / Type |
| :--- | :--- | :--- |
| DHT22 Temp & Humidity | `15` | `DHT22` |
| MQ Gas Sensor | `34` | Analog Input |
| Door Magnetic Sensor | `4` | `INPUT_PULLUP` |
| Green LED | `2` | `OUTPUT` (HIGH when door open `< 10s`) |
| Buzzer | `18` | `OUTPUT` (HIGH when door open `>= 10s`) |

## Project Structure

```text
MediTrackAI/
├── esp32/
│   └── MediTrackAI.ino
├── src/com/meditrack/
│   ├── MediTrackApp.java
│   ├── model/SensorData.java
│   ├── serial/Esp32DataSource.java
│   └── ui/
│       ├── DashboardPanel.java
│       ├── FontHelper.java
│       └── IntroSplashPanel.java
├── run.bat
└── README.md
```

## How to Run (Windows + JDK 21)

Double-click `run.bat`, or run from PowerShell / Command Prompt:

```powershell
mkdir out
javac -encoding UTF-8 -d out src\com\meditrack\model\SensorData.java src\com\meditrack\serial\Esp32DataSource.java src\com\meditrack\ui\FontHelper.java src\com\meditrack\ui\IntroSplashPanel.java src\com\meditrack\ui\DashboardPanel.java src\com\meditrack\MediTrackApp.java
java -cp out com.meditrack.MediTrackApp
```

## Live Browser Demo

Open the browser-based dashboard at **https://vandhu104.github.io/MediTrackAI/**. It includes simulated sensor readings, an interactive door alarm test, sensor sliders, and the startup diagnostics animation.

The browser demo uses simulated telemetry. For direct ESP32 serial communication, run the Java desktop application below.
