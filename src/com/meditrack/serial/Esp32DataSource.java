package com.meditrack.serial;

import com.meditrack.model.SensorData;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Manages live sensor data either from the built-in ESP32 sketch simulator
 * or a real ESP32 connected via Windows COM port (115200 baud).
 */
public class Esp32DataSource {
    private static final Pattern TEMP_PATTERN = Pattern.compile("Temperature:\\s*([-+]?\\d+(?:\\.\\d+)?)");
    private static final Pattern HUM_PATTERN = Pattern.compile("Humidity:\\s*([-+]?\\d+(?:\\.\\d+)?)");
    private static final Pattern GAS_PATTERN = Pattern.compile("Gas Level:\\s*(\\d+)");
    private static final Pattern OPEN_TIME_PATTERN = Pattern.compile("Open Time:\\s*(\\d+)");

    private final Consumer<SensorData> onData;
    private final Consumer<String> onLogLine;
    private final Consumer<String> onStatusChange;

    private ScheduledExecutorService simExecutor;
    private Process serialProcess;
    private Thread serialReaderThread;
    private final AtomicBoolean running = new AtomicBoolean(false);
    private boolean simulationMode = true;

    // Simulator state matching exact ESP32 sketch logic
    private volatile double simBaseTemp = 4.2; // Ideal medical cold-chain storage 2C - 8C
    private volatile double simBaseHum = 48.0;
    private volatile int simBaseGas = 320;
    private volatile boolean simDoorOpen = false;
    private long simDoorOpenStartMs = 0;
    private boolean simDoorWasOpen = false;

    public Esp32DataSource(
            Consumer<SensorData> onData,
            Consumer<String> onLogLine,
            Consumer<String> onStatusChange) {
        this.onData = onData;
        this.onLogLine = onLogLine;
        this.onStatusChange = onStatusChange;
    }

    public void startSimulation() {
        stop();
        simulationMode = true;
        running.set(true);
        onStatusChange.accept("SIMULATOR ACTIVE (ESP32 Sketch Logic)");
        onLogLine.accept("MEDI TRACK AI STARTED [SIMULATION MODE]");

        simExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "MediTrack-Simulator");
            t.setDaemon(true);
            return t;
        });

        simExecutor.scheduleAtFixedRate(this::emitSimulatedTick, 0, 1000, TimeUnit.MILLISECONDS);
    }

    private void emitSimulatedTick() {
        if (!running.get() || !simulationMode) {
            return;
        }
        double jitterT = (Math.random() - 0.5) * 0.25;
        double jitterH = (Math.random() - 0.5) * 0.8;
        int jitterG = (int) Math.round((Math.random() - 0.5) * 18);

        double temp = Math.round((simBaseTemp + jitterT) * 100.0) / 100.0;
        double hum = Math.max(5.0, Math.min(99.0, Math.round((simBaseHum + jitterH) * 100.0) / 100.0));
        int gas = Math.max(0, Math.min(4095, simBaseGas + jitterG));

        boolean doorOpen = simDoorOpen;
        long elapsedSec = 0;
        boolean greenLed = false;
        boolean buzzer = false;
        boolean alarm = false;

        if (doorOpen) {
            if (!simDoorWasOpen) {
                simDoorOpenStartMs = System.currentTimeMillis();
                simDoorWasOpen = true;
            }
            long elapsedMs = System.currentTimeMillis() - simDoorOpenStartMs;
            elapsedSec = elapsedMs / 1000L;
            if (elapsedMs < 10000L) {
                greenLed = true;
                buzzer = false;
            } else {
                greenLed = false;
                buzzer = true;
                alarm = true;
            }
        } else {
            simDoorWasOpen = false;
        }

        SensorData snapshot = new SensorData(temp, hum, gas, doorOpen, elapsedSec, greenLed, buzzer, alarm);
        onData.accept(snapshot);
        for (String line : snapshot.toSerialBlock().split("\\R")) {
            onLogLine.accept(line);
        }
    }

    public void startSerial(String comPort) {
        stop();
        simulationMode = false;
        running.set(true);
        onStatusChange.accept("CONNECTING TO " + comPort + " @ 115200...");

        serialReaderThread = new Thread(() -> runWindowsSerialBridge(comPort), "MediTrack-Serial-" + comPort);
        serialReaderThread.setDaemon(true);
        serialReaderThread.start();
    }

    private void runWindowsSerialBridge(String comPort) {
        String safePort = comPort.replaceAll("[^A-Za-z0-9]", "");
        String psScript = String.join("; ",
                "$ErrorActionPreference='Stop'",
                "$p = New-Object System.IO.Ports.SerialPort '" + safePort + "',115200,'None',8,'One'",
                "$p.ReadTimeout = 1500",
                "$p.Open()",
                "[Console]::Out.WriteLine('__CONNECTED__')",
                "try { while ($p.IsOpen) { try { $line = $p.ReadLine(); if ($null -ne $line) { [Console]::Out.WriteLine($line) } } catch [System.TimeoutException] {} } } finally { if ($p.IsOpen) { $p.Close() } }"
        );

        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "powershell.exe", "-NoProfile", "-ExecutionPolicy", "Bypass", "-Command", psScript);
            pb.redirectErrorStream(true);
            serialProcess = pb.start();

            double temp = 0.0;
            double hum = 0.0;
            int gas = 0;
            boolean doorOpen = false;
            long openSec = 0;
            boolean greenLed = false;
            boolean buzzer = false;
            boolean alarm = false;

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(serialProcess.getInputStream(), StandardCharsets.UTF_8))) {
                String rawLine;
                while (running.get() && (rawLine = reader.readLine()) != null) {
                    String line = rawLine.trim();
                    if (line.isEmpty()) {
                        continue;
                    }
                    if ("__CONNECTED__".equals(line)) {
                        onStatusChange.accept("LIVE ESP32 CONNECTED (" + safePort + ")");
                        onLogLine.accept("Connected to " + safePort + " @ 115200 baud");
                        continue;
                    }
                    onLogLine.accept(line);

                    Matcher mTemp = TEMP_PATTERN.matcher(line);
                    if (mTemp.find()) {
                        temp = Double.parseDouble(mTemp.group(1));
                        continue;
                    }
                    Matcher mHum = HUM_PATTERN.matcher(line);
                    if (mHum.find()) {
                        hum = Double.parseDouble(mHum.group(1));
                        continue;
                    }
                    Matcher mGas = GAS_PATTERN.matcher(line);
                    if (mGas.find()) {
                        gas = Integer.parseInt(mGas.group(1));
                        continue;
                    }
                    if (line.contains("Door Status: OPEN")) {
                        doorOpen = true;
                        continue;
                    }
                    if (line.contains("Door Status: CLOSED")) {
                        doorOpen = false;
                        openSec = 0;
                        greenLed = false;
                        buzzer = false;
                        alarm = false;
                        continue;
                    }
                    Matcher mOpen = OPEN_TIME_PATTERN.matcher(line);
                    if (mOpen.find()) {
                        openSec = Long.parseLong(mOpen.group(1));
                        greenLed = true;
                        buzzer = false;
                        alarm = false;
                        continue;
                    }
                    if (line.contains("ALARM: Door Open More Than 10 Seconds")) {
                        openSec = Math.max(openSec + 1, 10);
                        greenLed = false;
                        buzzer = true;
                        alarm = true;
                        continue;
                    }
                    if (line.startsWith("================================")) {
                        onData.accept(new SensorData(temp, hum, gas, doorOpen, openSec, greenLed, buzzer, alarm));
                    }
                }
            }
            if (running.get()) {
                onStatusChange.accept("SERIAL DISCONNECTED (" + safePort + ")");
            }
        } catch (Exception ex) {
            if (running.get()) {
                onStatusChange.accept("SERIAL ERROR: " + ex.getMessage());
                onLogLine.accept("[ERROR] Could not open " + safePort + ": " + ex.getMessage());
            }
        }
    }

    public static List<String> listAvailableComPorts() {
        List<String> ports = new ArrayList<>();
        try {
            ProcessBuilder pb = new ProcessBuilder(
                    "powershell.exe", "-NoProfile", "-Command",
                    "[System.IO.Ports.SerialPort]::GetPortNames() | Sort-Object");
            pb.redirectErrorStream(true);
            Process p = pb.start();
            try (BufferedReader br = new BufferedReader(
                    new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = br.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.toUpperCase().startsWith("COM")) {
                        ports.add(trimmed);
                    }
                }
            }
            p.waitFor(2, TimeUnit.SECONDS);
        } catch (Exception ignored) {
        }
        return ports;
    }

    public void setSimDoorOpen(boolean open) {
        this.simDoorOpen = open;
        if (!open) {
            this.simDoorWasOpen = false;
        }
    }

    public boolean isSimDoorOpen() {
        return simDoorOpen;
    }

    public void setSimBaseTemp(double simBaseTemp) {
        this.simBaseTemp = simBaseTemp;
    }

    public void setSimBaseHum(double simBaseHum) {
        this.simBaseHum = simBaseHum;
    }

    public void setSimBaseGas(int simBaseGas) {
        this.simBaseGas = simBaseGas;
    }

    public boolean isSimulationMode() {
        return simulationMode;
    }

    public void stop() {
        running.set(false);
        if (simExecutor != null) {
            simExecutor.shutdownNow();
            simExecutor = null;
        }
        if (serialProcess != null) {
            serialProcess.destroyForcibly();
            serialProcess = null;
        }
        if (serialReaderThread != null) {
            serialReaderThread.interrupt();
            serialReaderThread = null;
        }
    }
}
