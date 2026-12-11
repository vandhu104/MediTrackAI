package com.meditrack.model;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;

/**
 * Snapshot of all sensor and actuator states matching the MediTrack AI ESP32 sketch.
 */
public class SensorData {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final double temperatureC;
    private final double humidityPct;
    private final int gasLevel;
    private final boolean doorOpen;
    private final long doorOpenSeconds;
    private final boolean greenLedOn;
    private final boolean buzzerOn;
    private final boolean alarmActive;
    private final String timestamp;

    public SensorData(
            double temperatureC,
            double humidityPct,
            int gasLevel,
            boolean doorOpen,
            long doorOpenSeconds,
            boolean greenLedOn,
            boolean buzzerOn,
            boolean alarmActive) {
        this.temperatureC = temperatureC;
        this.humidityPct = humidityPct;
        this.gasLevel = gasLevel;
        this.doorOpen = doorOpen;
        this.doorOpenSeconds = doorOpenSeconds;
        this.greenLedOn = greenLedOn;
        this.buzzerOn = buzzerOn;
        this.alarmActive = alarmActive;
        this.timestamp = LocalTime.now().format(TIME_FMT);
    }

    public double getTemperatureC() {
        return temperatureC;
    }

    public double getHumidityPct() {
        return humidityPct;
    }

    public int getGasLevel() {
        return gasLevel;
    }

    public boolean isDoorOpen() {
        return doorOpen;
    }

    public long getDoorOpenSeconds() {
        return doorOpenSeconds;
    }

    public boolean isGreenLedOn() {
        return greenLedOn;
    }

    public boolean isBuzzerOn() {
        return buzzerOn;
    }

    public boolean isAlarmActive() {
        return alarmActive;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public String toSerialBlock() {
        StringBuilder sb = new StringBuilder();
        sb.append("================================\n");
        sb.append(String.format("Temperature: %.2f C\n", temperatureC));
        sb.append(String.format("Humidity: %.2f %%\n", humidityPct));
        sb.append("Gas Level: ").append(gasLevel).append("\n");
        if (doorOpen) {
            sb.append("Door Status: OPEN\n");
            if (alarmActive) {
                sb.append("ALARM: Door Open More Than 10 Seconds\n");
            } else {
                sb.append("Open Time: ").append(doorOpenSeconds).append(" sec\n");
            }
        } else {
            sb.append("Door Status: CLOSED\n");
        }
        sb.append("================================");
        return sb.toString();
    }
}
