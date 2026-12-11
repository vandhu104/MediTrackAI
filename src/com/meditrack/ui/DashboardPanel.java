package com.meditrack.ui;

import com.meditrack.model.SensorData;
import com.meditrack.serial.Esp32DataSource;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.util.List;

/**
 * Main live monitoring dashboard tailored to the MediTrack AI ESP32 sketch:
 * DHT22 (GPIO 15), MQ Gas (GPIO 34), Door Sensor (GPIO 4), Green LED (GPIO 2), Buzzer (GPIO 18).
 */
public class DashboardPanel extends JPanel {

    private static final Color BG_MAIN = new Color(8, 12, 19);
    private static final Color CARD_BG = new Color(15, 22, 34);
    private static final Color CARD_BORDER = new Color(34, 48, 70);
    private static final Color CYAN = new Color(0, 229, 255);
    private static final Color EMERALD = new Color(16, 235, 168);
    private static final Color AMBER = new Color(255, 184, 48);
    private static final Color ALARM_RED = new Color(255, 71, 87);
    private static final Color TEXT_PRIMARY = new Color(240, 246, 252);
    private static final Color TEXT_MUTED = new Color(138, 155, 178);

    private final Esp32DataSource dataSource;
    private final Runnable onReplayIntro;

    private final JLabel statusBadge = new JLabel("SIMULATOR ACTIVE");
    private final JComboBox<String> portCombo = new JComboBox<>();
    private final JButton toggleDoorBtn = new JButton("OPEN DOOR (TEST 10s ALARM)");
    private final JCheckBox soundAlertBox = new JCheckBox("Alarm Beep", true);

    private final JLabel tempValueLabel = new JLabel("--.- °C");
    private final JLabel tempSubLabel = new JLabel("DHT22 · GPIO 15");
    private final JProgressBar tempBar = new JProgressBar(0, 50);

    private final JLabel humValueLabel = new JLabel("--.- %");
    private final JLabel humSubLabel = new JLabel("DHT22 · GPIO 15");
    private final JProgressBar humBar = new JProgressBar(0, 100);

    private final JLabel gasValueLabel = new JLabel("---");
    private final JLabel gasSubLabel = new JLabel("MQ Sensor · GPIO 34 (ADC)");
    private final JProgressBar gasBar = new JProgressBar(0, 4095);

    private final JLabel doorValueLabel = new JLabel("CLOSED");
    private final JLabel doorSubLabel = new JLabel("Door Sensor · GPIO 4 (INPUT_PULLUP)");
    private final JProgressBar doorTimerBar = new JProgressBar(0, 10);

    private final LedIndicator greenLedIndicator = new LedIndicator("GREEN LED", "GPIO 2 · Door < 10s", EMERALD);
    private final LedIndicator buzzerIndicator = new LedIndicator("BUZZER ALARM", "GPIO 18 · Door >= 10s", ALARM_RED);
    private final JLabel alarmBanner = new JLabel("SYSTEM NORMAL — ALL THRESHOLDS STABLE");

    private final JTextArea serialLogArea = new JTextArea();
    private JPanel simControlsPanel;
    private long lastBeepMs = 0;

    public DashboardPanel(Runnable onReplayIntro) {
        this.onReplayIntro = onReplayIntro;
        setLayout(new BorderLayout(16, 16));
        setBackground(BG_MAIN);
        setBorder(new EmptyBorder(18, 22, 18, 22));

        this.dataSource = new Esp32DataSource(
                data -> SwingUtilities.invokeLater(() -> updateTelemetry(data)),
                line -> SwingUtilities.invokeLater(() -> appendSerialLine(line)),
                status -> SwingUtilities.invokeLater(() -> statusBadge.setText(status))
        );

        add(buildTopHeader(), BorderLayout.NORTH);
        add(buildCenterContent(), BorderLayout.CENTER);
        add(buildBottomConsole(), BorderLayout.SOUTH);

        refreshPorts();
    }

    public void startDataStream() {
        dataSource.startSimulation();
    }

    public void stopDataStream() {
        dataSource.stop();
    }

    private JPanel buildTopHeader() {
        JPanel header = new JPanel(new BorderLayout(12, 8));
        header.setOpaque(false);

        JPanel brandBox = new JPanel();
        brandBox.setLayout(new BoxLayout(brandBox, BoxLayout.Y_AXIS));
        brandBox.setOpaque(false);

        JLabel title = new JLabel("MEDI TRACK AI");
        title.setFont(FontHelper.titleFont(Font.BOLD, 26f));
        title.setForeground(TEXT_PRIMARY);

        JLabel subtitle = new JLabel("Project by Vandhana .S  ·  ESP32 Medical Environment & Door Guard");
        subtitle.setFont(FontHelper.uiFont(Font.PLAIN, 13f));
        subtitle.setForeground(CYAN);

        brandBox.add(title);
        brandBox.add(subtitle);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
        rightControls.setOpaque(false);

        statusBadge.setFont(FontHelper.monoFont(Font.BOLD, 11.5f));
        statusBadge.setForeground(EMERALD);
        statusBadge.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(16, 235, 168, 95), 1, true),
                new EmptyBorder(5, 10, 5, 10)));

        styleCombo(portCombo);
        JButton refreshBtn = createActionButton("Scan COM", new Color(24, 34, 50), TEXT_PRIMARY);
        refreshBtn.addActionListener(e -> refreshPorts());

        JButton connectComBtn = createActionButton("Connect ESP32", new Color(0, 120, 150), Color.WHITE);
        connectComBtn.addActionListener(e -> {
            Object selected = portCombo.getSelectedItem();
            if (selected != null && selected.toString().startsWith("COM")) {
                simControlsPanel.setVisible(false);
                dataSource.startSerial(selected.toString());
            } else {
                appendSerialLine("[INFO] No COM port selected. Use Simulator or plug in ESP32 and click Scan COM.");
            }
        });

        JButton simModeBtn = createActionButton("Simulator", new Color(18, 95, 76), Color.WHITE);
        simModeBtn.addActionListener(e -> {
            simControlsPanel.setVisible(true);
            dataSource.startSimulation();
        });

        JButton replayBtn = createActionButton("Replay Intro", new Color(28, 36, 52), CYAN);
        replayBtn.addActionListener(e -> onReplayIntro.run());

        rightControls.add(statusBadge);
        rightControls.add(portCombo);
        rightControls.add(refreshBtn);
        rightControls.add(connectComBtn);
        rightControls.add(simModeBtn);
        rightControls.add(replayBtn);

        header.add(brandBox, BorderLayout.WEST);
        header.add(rightControls, BorderLayout.EAST);
        return header;
    }

    private JPanel buildCenterContent() {
        JPanel center = new JPanel(new BorderLayout(14, 14));
        center.setOpaque(false);

        // 4 Sensor cards grid
        JPanel cardsGrid = new JPanel(new GridLayout(1, 4, 14, 14));
        cardsGrid.setOpaque(false);

        cardsGrid.add(createMetricCard("TEMPERATURE", tempValueLabel, tempSubLabel, tempBar, CYAN));
        cardsGrid.add(createMetricCard("HUMIDITY", humValueLabel, humSubLabel, humBar, new Color(72, 187, 255)));
        cardsGrid.add(createMetricCard("GAS LEVEL", gasValueLabel, gasSubLabel, gasBar, AMBER));
        cardsGrid.add(createMetricCard("DOOR GUARD (10s)", doorValueLabel, doorSubLabel, doorTimerBar, EMERALD));

        // Middle strip: Hardware GPIO Indicators + Simulator Controls
        JPanel middleStrip = new JPanel(new GridLayout(1, 2, 14, 14));
        middleStrip.setOpaque(false);

        middleStrip.add(buildHardwareStatusCard());
        simControlsPanel = buildSimulatorControlCard();
        middleStrip.add(simControlsPanel);

        center.add(cardsGrid, BorderLayout.CENTER);
        center.add(middleStrip, BorderLayout.SOUTH);
        return center;
    }

    private JPanel createMetricCard(
            String headerTitle,
            JLabel valueLabel,
            JLabel subLabel,
            JProgressBar bar,
            Color accent) {
        RoundedCard card = new RoundedCard();
        card.setLayout(new BorderLayout(8, 10));
        card.setBorder(new EmptyBorder(16, 18, 16, 18));

        JLabel titleLbl = new JLabel(headerTitle);
        titleLbl.setFont(FontHelper.uiFont(Font.BOLD, 12f));
        titleLbl.setForeground(TEXT_MUTED);

        valueLabel.setFont(FontHelper.titleFont(Font.BOLD, 32f));
        valueLabel.setForeground(accent);

        subLabel.setFont(FontHelper.monoFont(Font.PLAIN, 11.5f));
        subLabel.setForeground(TEXT_MUTED);

        bar.setPreferredSize(new Dimension(100, 10));
        bar.setBackground(new Color(24, 34, 48));
        bar.setForeground(accent);
        bar.setBorderPainted(false);

        JPanel body = new JPanel();
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setOpaque(false);
        body.add(Box.createVerticalStrut(4));
        body.add(valueLabel);
        body.add(Box.createVerticalStrut(6));
        body.add(subLabel);

        card.add(titleLbl, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.add(bar, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildHardwareStatusCard() {
        RoundedCard card = new RoundedCard();
        card.setLayout(new BorderLayout(10, 10));
        card.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel topRow = new JPanel(new BorderLayout());
        topRow.setOpaque(false);
        JLabel hdr = new JLabel("ESP32 OUTPUT PINS & ALARM STATE");
        hdr.setFont(FontHelper.uiFont(Font.BOLD, 12f));
        hdr.setForeground(TEXT_MUTED);

        soundAlertBox.setOpaque(false);
        soundAlertBox.setForeground(TEXT_MUTED);
        soundAlertBox.setFont(FontHelper.uiFont(Font.PLAIN, 12f));
        topRow.add(hdr, BorderLayout.WEST);
        topRow.add(soundAlertBox, BorderLayout.EAST);

        JPanel leds = new JPanel(new GridLayout(1, 2, 12, 0));
        leds.setOpaque(false);
        leds.add(greenLedIndicator);
        leds.add(buzzerIndicator);

        alarmBanner.setFont(FontHelper.monoFont(Font.BOLD, 12.5f));
        alarmBanner.setForeground(EMERALD);

        card.add(topRow, BorderLayout.NORTH);
        card.add(leds, BorderLayout.CENTER);
        card.add(alarmBanner, BorderLayout.SOUTH);
        return card;
    }

    private JPanel buildSimulatorControlCard() {
        RoundedCard card = new RoundedCard();
        card.setLayout(new BorderLayout(10, 8));
        card.setBorder(new EmptyBorder(14, 18, 14, 18));

        JPanel top = new JPanel(new BorderLayout(10, 0));
        top.setOpaque(false);
        JLabel hdr = new JLabel("INTERACTIVE SENSOR SIMULATOR");
        hdr.setFont(FontHelper.uiFont(Font.BOLD, 12f));
        hdr.setForeground(TEXT_MUTED);

        toggleDoorBtn.setFont(FontHelper.uiFont(Font.BOLD, 12f));
        toggleDoorBtn.setBackground(new Color(14, 118, 92));
        toggleDoorBtn.setForeground(Color.WHITE);
        toggleDoorBtn.setFocusPainted(false);
        toggleDoorBtn.setBorder(new EmptyBorder(6, 12, 6, 12));
        toggleDoorBtn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        toggleDoorBtn.addActionListener(e -> {
            boolean nextOpen = !dataSource.isSimDoorOpen();
            dataSource.setSimDoorOpen(nextOpen);
            if (nextOpen) {
                toggleDoorBtn.setText("CLOSE DOOR");
                toggleDoorBtn.setBackground(new Color(185, 55, 68));
            } else {
                toggleDoorBtn.setText("OPEN DOOR (TEST 10s ALARM)");
                toggleDoorBtn.setBackground(new Color(14, 118, 92));
            }
        });

        top.add(hdr, BorderLayout.WEST);
        top.add(toggleDoorBtn, BorderLayout.EAST);

        JPanel sliders = new JPanel(new GridLayout(3, 1, 4, 2));
        sliders.setOpaque(false);
        sliders.add(createSliderRow("Temp (°C)", 0, 45, 4, v -> dataSource.setSimBaseTemp(v)));
        sliders.add(createSliderRow("Humidity (%)", 15, 95, 48, v -> dataSource.setSimBaseHum(v)));
        sliders.add(createSliderRow("Gas ADC", 100, 3500, 320, v -> dataSource.setSimBaseGas(v)));

        card.add(top, BorderLayout.NORTH);
        card.add(sliders, BorderLayout.CENTER);
        return card;
    }

    private JPanel createSliderRow(String name, int min, int max, int init, java.util.function.IntConsumer onChange) {
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.setOpaque(false);
        JLabel lbl = new JLabel(name);
        lbl.setPreferredSize(new Dimension(92, 20));
        lbl.setFont(FontHelper.uiFont(Font.PLAIN, 12f));
        lbl.setForeground(TEXT_MUTED);

        JSlider slider = new JSlider(min, max, init);
        slider.setOpaque(false);
        JLabel valLbl = new JLabel(String.valueOf(init));
        valLbl.setPreferredSize(new Dimension(42, 20));
        valLbl.setFont(FontHelper.monoFont(Font.BOLD, 12f));
        valLbl.setForeground(TEXT_PRIMARY);

        slider.addChangeListener(e -> {
            int val = slider.getValue();
            valLbl.setText(String.valueOf(val));
            onChange.accept(val);
        });

        row.add(lbl, BorderLayout.WEST);
        row.add(slider, BorderLayout.CENTER);
        row.add(valLbl, BorderLayout.EAST);
        return row;
    }

    private JPanel buildBottomConsole() {
        RoundedCard card = new RoundedCard();
        card.setLayout(new BorderLayout(6, 6));
        card.setBorder(new EmptyBorder(10, 14, 10, 14));
        card.setPreferredSize(new Dimension(100, 155));

        JLabel hdr = new JLabel("LIVE SERIAL MONITOR (115200 BAUD)");
        hdr.setFont(FontHelper.monoFont(Font.BOLD, 11.5f));
        hdr.setForeground(CYAN);

        serialLogArea.setEditable(false);
        serialLogArea.setBackground(new Color(6, 9, 15));
        serialLogArea.setForeground(new Color(184, 224, 212));
        serialLogArea.setFont(FontHelper.monoFont(Font.PLAIN, 12f));
        serialLogArea.setBorder(new EmptyBorder(6, 8, 6, 8));

        JScrollPane scroll = new JScrollPane(serialLogArea);
        scroll.setBorder(BorderFactory.createLineBorder(CARD_BORDER));

        card.add(hdr, BorderLayout.NORTH);
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    private void updateTelemetry(SensorData d) {
        tempValueLabel.setText(String.format("%.1f °C", d.getTemperatureC()));
        tempBar.setValue((int) Math.max(0, Math.min(50, Math.round(d.getTemperatureC()))));
        if (d.getTemperatureC() > 10.0) {
            tempValueLabel.setForeground(AMBER);
            tempBar.setForeground(AMBER);
        } else {
            tempValueLabel.setForeground(CYAN);
            tempBar.setForeground(CYAN);
        }

        humValueLabel.setText(String.format("%.1f %%", d.getHumidityPct()));
        humBar.setValue((int) Math.max(0, Math.min(100, Math.round(d.getHumidityPct()))));

        gasValueLabel.setText(String.valueOf(d.getGasLevel()));
        gasBar.setValue(Math.max(0, Math.min(4095, d.getGasLevel())));
        if (d.getGasLevel() >= 1800) {
            gasValueLabel.setForeground(ALARM_RED);
            gasBar.setForeground(ALARM_RED);
            gasSubLabel.setText("MQ Sensor · GPIO 34  [HIGH GAS!]");
        } else if (d.getGasLevel() >= 900) {
            gasValueLabel.setForeground(AMBER);
            gasBar.setForeground(AMBER);
            gasSubLabel.setText("MQ Sensor · GPIO 34  [ELEVATED]");
        } else {
            gasValueLabel.setForeground(EMERALD);
            gasBar.setForeground(EMERALD);
            gasSubLabel.setText("MQ Sensor · GPIO 34  [AIR CLEAN]");
        }

        if (d.isDoorOpen()) {
            doorValueLabel.setText("OPEN (" + d.getDoorOpenSeconds() + "s)");
            doorTimerBar.setValue((int) Math.min(10, d.getDoorOpenSeconds()));
            if (d.isAlarmActive()) {
                doorValueLabel.setForeground(ALARM_RED);
                doorTimerBar.setForeground(ALARM_RED);
                doorSubLabel.setText("ALARM: Door Open > 10 Seconds!");
                alarmBanner.setText("ALARM: DOOR OPEN MORE THAN 10 SECONDS  (BUZZER GPIO 18 ACTIVE)");
                alarmBanner.setForeground(ALARM_RED);

                long now = System.currentTimeMillis();
                if (soundAlertBox.isSelected() && now - lastBeepMs >= 1000) {
                    lastBeepMs = now;
                    Toolkit.getDefaultToolkit().beep();
                }
            } else {
                doorValueLabel.setForeground(AMBER);
                doorTimerBar.setForeground(EMERALD);
                doorSubLabel.setText("Open timer: " + d.getDoorOpenSeconds() + " / 10 sec");
                alarmBanner.setText("DOOR OPEN < 10s — GREEN LED (GPIO 2) HIGH");
                alarmBanner.setForeground(EMERALD);
            }
        } else {
            doorValueLabel.setText("CLOSED");
            doorValueLabel.setForeground(EMERALD);
            doorTimerBar.setValue(0);
            doorTimerBar.setForeground(EMERALD);
            doorSubLabel.setText("Door Sensor · GPIO 4 (Secured)");
            alarmBanner.setText("SYSTEM NORMAL — DOOR CLOSED, LED & BUZZER LOW");
            alarmBanner.setForeground(EMERALD);
        }

        greenLedIndicator.setActive(d.isGreenLedOn());
        buzzerIndicator.setActive(d.isBuzzerOn());
    }

    private void appendSerialLine(String line) {
        serialLogArea.append(line + "\n");
        if (serialLogArea.getLineCount() > 240) {
            try {
                int end = serialLogArea.getLineEndOffset(60);
                serialLogArea.replaceRange("", 0, end);
            } catch (Exception ignored) {
            }
        }
        serialLogArea.setCaretPosition(serialLogArea.getDocument().getLength());
    }

    private void refreshPorts() {
        portCombo.removeAllItems();
        List<String> ports = Esp32DataSource.listAvailableComPorts();
        if (ports.isEmpty()) {
            portCombo.addItem("No COM Port");
        } else {
            for (String p : ports) {
                portCombo.addItem(p);
            }
        }
    }

    private static JButton createActionButton(String text, Color bg, Color fg) {
        JButton btn = new JButton(text);
        btn.setFont(FontHelper.uiFont(Font.BOLD, 12f));
        btn.setBackground(bg);
        btn.setForeground(fg);
        btn.setFocusPainted(false);
        btn.setBorder(new EmptyBorder(6, 12, 6, 12));
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return btn;
    }

    private static void styleCombo(JComboBox<String> combo) {
        combo.setFont(FontHelper.monoFont(Font.PLAIN, 12f));
        combo.setBackground(new Color(20, 28, 42));
        combo.setForeground(TEXT_PRIMARY);
        combo.setPreferredSize(new Dimension(118, 30));
    }

    private static class RoundedCard extends JPanel {
        RoundedCard() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            RoundRectangle2D rect = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 16, 16);
            g2.setColor(CARD_BG);
            g2.fill(rect);
            g2.setColor(CARD_BORDER);
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(rect);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    private static class LedIndicator extends JPanel {
        private final String label;
        private final String pinText;
        private final Color activeColor;
        private boolean active = false;

        LedIndicator(String label, String pinText, Color activeColor) {
            this.label = label;
            this.pinText = pinText;
            this.activeColor = activeColor;
            setOpaque(false);
            setPreferredSize(new Dimension(140, 52));
        }

        void setActive(boolean active) {
            if (this.active != active) {
                this.active = active;
                repaint();
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            RoundRectangle2D bg = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, 12, 12);
            g2.setColor(active ? new Color(activeColor.getRed(), activeColor.getGreen(), activeColor.getBlue(), 26)
                    : new Color(18, 25, 38));
            g2.fill(bg);
            g2.setColor(active ? activeColor : new Color(42, 56, 78));
            g2.setStroke(new BasicStroke(1.2f));
            g2.draw(bg);

            int cy = getHeight() / 2;
            if (active) {
                g2.setColor(new Color(activeColor.getRed(), activeColor.getGreen(), activeColor.getBlue(), 75));
                g2.fill(new Ellipse2D.Double(10, cy - 13, 26, 26));
                g2.setColor(activeColor);
            } else {
                g2.setColor(new Color(55, 68, 86));
            }
            g2.fill(new Ellipse2D.Double(15, cy - 8, 16, 16));

            g2.setFont(FontHelper.uiFont(Font.BOLD, 12.5f));
            g2.setColor(active ? Color.WHITE : TEXT_MUTED);
            g2.drawString(label + (active ? " [HIGH]" : " [LOW]"), 42, cy - 2);

            g2.setFont(FontHelper.monoFont(Font.PLAIN, 11f));
            g2.setColor(TEXT_MUTED);
            g2.drawString(pinText, 42, cy + 15);

            g2.dispose();
        }
    }
}
