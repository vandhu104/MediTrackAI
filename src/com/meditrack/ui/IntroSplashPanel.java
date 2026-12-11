package com.meditrack.ui;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Toolkit;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Cinematic 60 FPS startup experience for MediTrack AI:
 * 1. Pitch-black screen with motion-edit ECG trace, pulse waves, and particles
 * 2. Kinetic reveal of "MEDI TRACK AI" project title
 * 3. Black transition to stylish signature credit: "Project by Vandhana .S"
 * 4. "MediTrack AI" sensor check diagnostics with live animated loading bar
 */
public class IntroSplashPanel extends JPanel {

    // Timeline milestones in seconds
    private static final double T_MOTION_END = 1.85;
    private static final double T_TITLE_END = 4.45;
    private static final double T_CREDIT_END = 7.15;
    private static final double T_SENSORS_START = 7.25;
    private static final double T_SENSORS_END = 12.10;
    private static final double T_OUTRO_END = 12.85;

    private static final Color BG_BLACK = new Color(3, 5, 9);
    private static final Color CYAN_GLOW = new Color(0, 229, 255);
    private static final Color EMERALD_GLOW = new Color(16, 235, 168);
    private static final Color PLATINUM = new Color(242, 247, 252);
    private static final Color MUTED_TEXT = new Color(138, 155, 178);

    private static class Particle {
        double x, y, vx, vy, size, alpha;
        Color color;
    }

    private static class SensorCheckItem {
        final String name;
        final String detail;
        final String okBadge;
        final double startSec;
        final double doneSec;

        SensorCheckItem(String name, String detail, String okBadge, double startSec, double doneSec) {
            this.name = name;
            this.detail = detail;
            this.okBadge = okBadge;
            this.startSec = startSec;
            this.doneSec = doneSec;
        }
    }

    private final List<Particle> particles = new ArrayList<>();
    private final List<SensorCheckItem> sensorChecks = new ArrayList<>();
    private final Runnable onIntroComplete;

    private Timer frameTimer;
    private long startTimeNs;
    private double elapsedSec = 0.0;
    private boolean completed = false;
    private boolean skipHovered = false;
    private RoundRectangle2D skipBounds = new RoundRectangle2D.Double();

    public IntroSplashPanel(Runnable onIntroComplete) {
        this.onIntroComplete = onIntroComplete;
        setBackground(Color.BLACK);
        setDoubleBuffered(true);
        setFocusable(true);

        initParticles();
        initSensorChecks();
        initInteractions();
    }

    private void initParticles() {
        Random rnd = new Random(42L);
        for (int i = 0; i < 65; i++) {
            Particle p = new Particle();
            p.x = rnd.nextDouble();
            p.y = rnd.nextDouble();
            p.vx = (rnd.nextDouble() - 0.5) * 0.025;
            p.vy = -0.01 - rnd.nextDouble() * 0.03;
            p.size = 1.5 + rnd.nextDouble() * 3.0;
            p.alpha = 0.12 + rnd.nextDouble() * 0.45;
            p.color = (i % 3 == 0) ? EMERALD_GLOW : CYAN_GLOW;
            particles.add(p);
        }
    }

    private void initSensorChecks() {
        sensorChecks.add(new SensorCheckItem(
                "ESP32 Controller & Serial Link",
                "Initializing 115200 baud telemetry pipeline",
                "LINK OK",
                7.40, 8.20));
        sensorChecks.add(new SensorCheckItem(
                "DHT22 Climate Sensor (GPIO 15)",
                "Checking Temperature (°C) & Humidity (%) calibration",
                "READY",
                8.20, 9.10));
        sensorChecks.add(new SensorCheckItem(
                "MQ Gas Sensor (GPIO 34 / ADC)",
                "Stabilizing air quality & analog gas baseline",
                "ONLINE",
                9.10, 10.00));
        sensorChecks.add(new SensorCheckItem(
                "Door Magnetic Sensor (GPIO 4)",
                "Verifying INPUT_PULLUP & 10-second open timer",
                "ARMED",
                10.00, 10.90));
        sensorChecks.add(new SensorCheckItem(
                "Green LED (GPIO 2) & Buzzer (GPIO 18)",
                "Testing status indicator & alarm relay output",
                "VERIFIED",
                10.90, 11.75));
    }

    private void initInteractions() {
        addMouseMotionListener(new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                boolean hovered = skipBounds.contains(e.getPoint());
                if (hovered != skipHovered) {
                    skipHovered = hovered;
                    repaint();
                }
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (skipBounds.contains(e.getPoint())) {
                    finishIntro();
                }
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                int code = e.getKeyCode();
                if (code == KeyEvent.VK_SPACE || code == KeyEvent.VK_ENTER || code == KeyEvent.VK_ESCAPE) {
                    finishIntro();
                }
            }
        });
    }

    public void startIntro() {
        completed = false;
        elapsedSec = 0.0;
        startTimeNs = System.nanoTime();
        if (frameTimer != null) {
            frameTimer.stop();
        }
        frameTimer = new Timer(16, e -> tick());
        frameTimer.start();
        requestFocusInWindow();
    }

    public void stopIntro() {
        if (frameTimer != null) {
            frameTimer.stop();
            frameTimer = null;
        }
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, Math.max(0.001, (now - startTimeNs) / 1_000_000_000.0 - elapsedSec));
        elapsedSec = (now - startTimeNs) / 1_000_000_000.0;

        for (Particle p : particles) {
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            if (p.y < -0.05) {
                p.y = 1.05;
            }
            if (p.x < -0.05) {
                p.x = 1.05;
            } else if (p.x > 1.05) {
                p.x = -0.05;
            }
        }

        repaint();

        if (elapsedSec >= T_OUTRO_END && !completed) {
            finishIntro();
        }
    }

    private void finishIntro() {
        if (completed) {
            return;
        }
        completed = true;
        stopIntro();
        onIntroComplete.run();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        enableQualityHints(g2);

        int w = getWidth();
        int h = getHeight();

        // Base pitch-black background
        g2.setColor(Color.BLACK);
        g2.fillRect(0, 0, w, h);

        // Ambient obsidian radial glow that gently breathes after initial black beat
        double ambientStrength = smoothstep(0.25, 1.8, elapsedSec);
        if (ambientStrength > 0.01) {
            paintAmbientBackdrop(g2, w, h, (float) ambientStrength);
        }

        // Phase 1: Motion-edit opening (pulse rings, laser scanline, ECG wave)
        if (elapsedSec < T_TITLE_END) {
            paintOpeningMotionEffects(g2, w, h);
        }

        // Phase 2: Project Title ("MEDI TRACK AI")
        if (elapsedSec >= 1.50 && elapsedSec <= 4.70) {
            paintProjectTitlePhase(g2, w, h);
        }

        // Black motion-edit curtain wipe between Title and Credit
        if (elapsedSec >= 4.10 && elapsedSec <= 4.85) {
            paintMotionWipe(g2, w, h, (elapsedSec - 4.10) / 0.75, false);
        }

        // Phase 3: "Project by Vandhana .S" in stylish font + black transition
        if (elapsedSec >= 4.35 && elapsedSec <= 7.35) {
            paintCreditPhase(g2, w, h);
        }

        // Black motion-edit curtain wipe between Credit and Sensor Checks
        if (elapsedSec >= 6.85 && elapsedSec <= 7.55) {
            paintMotionWipe(g2, w, h, (elapsedSec - 6.85) / 0.70, true);
        }

        // Phase 4: MediTrack AI Sensor Checks & Loading Bar
        if (elapsedSec >= T_SENSORS_START) {
            paintSensorCheckPhase(g2, w, h);
        }

        // Subtle cinematic letterbox bars & skip control
        paintCinematicChrome(g2, w, h);

        // Final fade-out to black before switching to dashboard
        if (elapsedSec > T_SENSORS_END) {
            float fadeOut = (float) clamp01((elapsedSec - T_SENSORS_END) / (T_OUTRO_END - T_SENSORS_END));
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, easeInOutCubic(fadeOut)));
            g2.setColor(Color.BLACK);
            g2.fillRect(0, 0, w, h);
        }

        g2.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    private void paintAmbientBackdrop(Graphics2D g2, int w, int h, float strength) {
        Composite orig = g2.getComposite();

        // Deep obsidian radial highlight
        float radius = Math.max(w, h) * 0.68f;
        RadialGradientPaint rgp = new RadialGradientPaint(
                new Point2D.Float(w / 2f, h / 2f),
                radius,
                new float[]{0f, 0.55f, 1f},
                new Color[]{
                        new Color(6, 32, 42, Math.round(135 * strength)),
                        new Color(4, 14, 22, Math.round(90 * strength)),
                        new Color(0, 0, 0, 255)
                });
        g2.setPaint(rgp);
        g2.fillRect(0, 0, w, h);

        // Subtle animated micro-grid
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.045f * strength));
        g2.setColor(CYAN_GLOW);
        g2.setStroke(new BasicStroke(1f));
        int grid = 48;
        int offset = (int) ((elapsedSec * 14) % grid);
        for (int x = offset; x < w; x += grid) {
            g2.drawLine(x, 0, x, h);
        }
        for (int y = offset; y < h; y += grid) {
            g2.drawLine(0, y, w, y);
        }

        // Floating particles
        for (Particle p : particles) {
            float a = (float) (p.alpha * strength);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, clamp01(a)));
            g2.setColor(p.color);
            double px = p.x * w;
            double py = p.y * h;
            g2.fill(new Ellipse2D.Double(px, py, p.size, p.size));
        }

        g2.setComposite(orig);
    }

    private void paintOpeningMotionEffects(Graphics2D g2, int w, int h) {
        Composite orig = g2.getComposite();
        double cx = w / 2.0;
        double cy = h / 2.0;

        // Expanding pulse rings from center
        for (int i = 0; i < 3; i++) {
            double localT = elapsedSec - i * 0.35;
            if (localT > 0 && localT < 2.2) {
                double progress = localT / 2.2;
                double radius = easeOutCubic(progress) * Math.min(w, h) * 0.52;
                float alpha = (float) ((1.0 - progress) * 0.55);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, clamp01(alpha)));
                g2.setColor(i % 2 == 0 ? CYAN_GLOW : EMERALD_GLOW);
                g2.setStroke(new BasicStroke((float) (2.8 - progress * 2.0)));
                g2.draw(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
            }
        }

        // Sweeping horizontal ECG heartbeat pulse across black screen
        double ecgFade = 1.0 - smoothstep(1.9, 2.8, elapsedSec);
        if (ecgFade > 0.01) {
            double sweepProgress = clamp01(elapsedSec / 1.75);
            int maxX = (int) (w * sweepProgress);
            GeneralPath ecg = new GeneralPath();
            int steps = Math.max(2, maxX / 4);
            for (int i = 0; i <= steps; i++) {
                double x = (double) i / steps * maxX;
                double nx = x / w;
                double yOffset = computeEcgOffset(nx, elapsedSec) * Math.min(85, h * 0.13);
                double y = cy + yOffset;
                if (i == 0) {
                    ecg.moveTo(x, y);
                } else {
                    ecg.lineTo(x, y);
                }
            }

            // Outer glow
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.25 * ecgFade)));
            g2.setColor(EMERALD_GLOW);
            g2.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(ecg);

            // Crisp core line
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.92 * ecgFade)));
            g2.setColor(CYAN_GLOW);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(ecg);

            // Bright leading dot
            if (sweepProgress > 0.02 && sweepProgress < 0.99) {
                double headY = cy + computeEcgOffset(sweepProgress, elapsedSec) * Math.min(85, h * 0.13);
                g2.setColor(Color.WHITE);
                g2.fill(new Ellipse2D.Double(maxX - 4, headY - 4, 8, 8));
            }
        }

        g2.setComposite(orig);
    }

    private double computeEcgOffset(double nx, double time) {
        double center = 0.50;
        double dist = nx - center;
        double wave = 0.0;
        // Sharp P-Q-R-S-T medical pulse around center + gentle secondary ripple
        wave += 0.16 * Math.exp(-Math.pow((dist + 0.075) / 0.012, 2));
        wave -= 0.25 * Math.exp(-Math.pow((dist + 0.022) / 0.006, 2));
        wave += 1.00 * Math.exp(-Math.pow(dist / 0.007, 2));
        wave -= 0.42 * Math.exp(-Math.pow((dist - 0.018) / 0.006, 2));
        wave += 0.24 * Math.exp(-Math.pow((dist - 0.070) / 0.016, 2));
        wave += 0.03 * Math.sin(nx * 24.0 - time * 6.0);
        return -wave;
    }

    private void paintProjectTitlePhase(Graphics2D g2, int w, int h) {
        Composite orig = g2.getComposite();
        double inP = smoothstep(1.55, 2.45, elapsedSec);
        double outP = 1.0 - smoothstep(4.05, 4.55, elapsedSec);
        float alpha = (float) clamp01(inP * outP);
        if (alpha <= 0.01f) {
            return;
        }

        double motionY = (1.0 - easeOutCubic(inP)) * 34.0 - smoothstep(4.05, 4.55, elapsedSec) * 28.0;
        double scale = 0.92 + 0.08 * easeOutCubic(inP);
        int extraSpacing = (int) Math.round((1.0 - easeOutCubic(inP)) * 18.0);

        Graphics2D tg = (Graphics2D) g2.create();
        tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        tg.translate(w / 2.0, h / 2.0 + motionY);
        tg.scale(scale, scale);

        // Top eyebrow label
        Font tagFont = FontHelper.uiFont(Font.BOLD, 13f);
        tg.setFont(tagFont);
        String eyebrow = "ESP32 COLD-CHAIN & AIR TELEMETRY";
        drawTrackedCenteredString(tg, eyebrow, 0, -64, 5, new Color(0, 229, 255, 200));

        // Main Project Title: MEDI TRACK AI
        String title = "MEDI TRACK AI";
        Font titleFont = FontHelper.titleFont(Font.BOLD, Math.min(72f, w * 0.068f));
        tg.setFont(titleFont);
        FontMetrics fm = tg.getFontMetrics();
        int totalW = measureTrackedWidth(fm, title, 4 + extraSpacing);

        // Glow behind title
        tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.26f));
        drawTrackedCenteredString(tg, title, 0, 14, 4 + extraSpacing, CYAN_GLOW);

        // Gradient sweep across letters
        tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        double sweep = clamp01((elapsedSec - 2.1) / 1.5);
        float sweepX = (float) (-totalW / 2.0 + totalW * sweep);
        Paint titlePaint = new LinearGradientPaint(
                sweepX - 140f, -20f, sweepX + 140f, 30f,
                new float[]{0f, 0.45f, 0.52f, 1f},
                new Color[]{PLATINUM, CYAN_GLOW, Color.WHITE, EMERALD_GLOW});
        drawTrackedCenteredString(tg, title, 0, 12, 4 + extraSpacing, titlePaint);

        // Animated underline beam
        double lineProgress = easeOutCubic(smoothstep(1.95, 2.85, elapsedSec));
        int lineHalf = (int) (Math.min(300, totalW * 0.56) * lineProgress);
        GradientPaint linePaint = new GradientPaint(
                -lineHalf, 0, new Color(0, 229, 255, 0),
                0, 0, EMERALD_GLOW, true);
        tg.setPaint(linePaint);
        tg.setStroke(new BasicStroke(2.4f));
        tg.drawLine(-lineHalf, 34, lineHalf, 34);

        // Subtitle
        double subAlpha = smoothstep(2.35, 3.05, elapsedSec);
        tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (alpha * subAlpha)));
        tg.setFont(FontHelper.uiFont(Font.PLAIN, 16f));
        drawTrackedCenteredString(
                tg,
                "Intelligent Medical Environment & Door Guard",
                0, 68, 2, MUTED_TEXT);

        tg.dispose();
        g2.setComposite(orig);
    }

    private void paintCreditPhase(Graphics2D g2, int w, int h) {
        Composite orig = g2.getComposite();
        double inP = smoothstep(4.50, 5.25, elapsedSec);
        double outP = 1.0 - smoothstep(6.70, 7.20, elapsedSec);
        float alpha = (float) clamp01(inP * outP);
        if (alpha <= 0.01f) {
            return;
        }

        double slideY = (1.0 - easeOutCubic(inP)) * 28.0 - smoothstep(6.70, 7.20, elapsedSec) * 24.0;

        Graphics2D cg = (Graphics2D) g2.create();
        cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        cg.translate(w / 2.0, h / 2.0 + slideY);

        // "PROJECT BY" tracked header
        cg.setFont(FontHelper.uiFont(Font.BOLD, 14f));
        drawTrackedCenteredString(cg, "PROJECT BY", 0, -52, 7, new Color(16, 235, 168, 220));

        // Stylish signature font for "Vandhana .S"
        String author = "Vandhana .S";
        Font sigFont = FontHelper.stylishCreditFont(Font.ITALIC, Math.min(78f, w * 0.075f));
        cg.setFont(sigFont);
        FontMetrics fm = cg.getFontMetrics();
        int textW = fm.stringWidth(author);

        // Soft cyan-emerald aura
        cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.25f));
        cg.setColor(CYAN_GLOW);
        cg.drawString(author, -textW / 2 + 2, 18);

        // Stylish shimmer fill
        cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        double shimmer = clamp01((elapsedSec - 4.85) / 1.65);
        float sx = (float) (-textW / 2.0 + textW * shimmer);
        Paint sigPaint = new LinearGradientPaint(
                sx - 120f, -20f, sx + 120f, 30f,
                new float[]{0f, 0.45f, 0.55f, 1f},
                new Color[]{PLATINUM, new Color(175, 248, 255), Color.WHITE, new Color(115, 255, 216)});
        cg.setPaint(sigPaint);
        cg.drawString(author, -textW / 2, 16);

        // Animated calligraphic underline flourish
        double flourishP = easeOutCubic(smoothstep(4.95, 5.95, elapsedSec));
        int fHalf = (int) (Math.max(150, textW * 0.46) * flourishP);
        cg.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        cg.setPaint(new GradientPaint(-fHalf, 0, new Color(0, 229, 255, 20), 0, 0, CYAN_GLOW, true));
        cg.drawLine(-fHalf, 40, fHalf, 40);

        // Small glowing diamond at center of underline
        if (flourishP > 0.2) {
            cg.setColor(EMERALD_GLOW);
            cg.fill(new Ellipse2D.Double(-3.5, 36.5, 7, 7));
        }

        cg.dispose();
        g2.setComposite(orig);
    }

    private void paintMotionWipe(Graphics2D g2, int w, int h, double progress, boolean reverse) {
        double p = clamp01(progress);
        if (p <= 0.0 || p >= 1.0) {
            return;
        }
        Composite orig = g2.getComposite();
        // Sweeping dark shutter + glowing laser edge across the screen
        double bandCenter = reverse ? (1.0 - p) * (w + 260) - 130 : p * (w + 260) - 130;
        float intensity = (float) Math.sin(p * Math.PI);

        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.55f * intensity));
        GradientPaint wipePaint = new GradientPaint(
                (float) (bandCenter - 150), 0, new Color(0, 0, 0, 0),
                (float) bandCenter, 0, new Color(0, 0, 0, 255), true);
        g2.setPaint(wipePaint);
        g2.fillRect((int) (bandCenter - 150), 0, 300, h);

        // Thin bright cyan motion streak
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.75f * intensity));
        g2.setColor(CYAN_GLOW);
        g2.setStroke(new BasicStroke(2f));
        g2.drawLine((int) bandCenter, 0, (int) bandCenter, h);

        g2.setComposite(orig);
    }

    private void paintSensorCheckPhase(Graphics2D g2, int w, int h) {
        Composite orig = g2.getComposite();
        double enterP = smoothstep(T_SENSORS_START, T_SENSORS_START + 0.65, elapsedSec);
        float alpha = (float) clamp01(enterP);

        Graphics2D sg = (Graphics2D) g2.create();
        sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));

        int panelW = Math.min(720, w - 80);
        int leftX = (w - panelW) / 2;
        int topY = Math.max(68, (h - 460) / 2);

        // Header: MediTrack AI + Diagnostics status
        sg.setFont(FontHelper.titleFont(Font.BOLD, 30f));
        sg.setPaint(new GradientPaint(leftX, topY, PLATINUM, leftX + 260, topY, CYAN_GLOW));
        sg.drawString("MEDI TRACK AI", leftX, topY + 24);

        sg.setFont(FontHelper.uiFont(Font.PLAIN, 14f));
        sg.setColor(MUTED_TEXT);
        sg.drawString("Hardware & Sensor Diagnostics  ·  Waiting for all sensors check...", leftX, topY + 48);

        // Compute overall loading progress (0.0 -> 1.0)
        double overallProgress = computeSensorProgress();
        int pct = (int) Math.round(overallProgress * 100.0);

        // Draw sensor rows
        int listY = topY + 78;
        int rowH = 54;
        for (int i = 0; i < sensorChecks.size(); i++) {
            SensorCheckItem item = sensorChecks.get(i);
            int ry = listY + i * (rowH + 10);

            boolean started = elapsedSec >= item.startSec;
            boolean done = elapsedSec >= item.doneSec;
            double rowAppear = smoothstep(T_SENSORS_START + i * 0.08, T_SENSORS_START + 0.45 + i * 0.08, elapsedSec);

            sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (alpha * rowAppear)));

            // Row card background
            RoundRectangle2D card = new RoundRectangle2D.Double(leftX, ry, panelW, rowH, 14, 14);
            if (done) {
                sg.setColor(new Color(12, 34, 34, 210));
            } else if (started) {
                sg.setColor(new Color(12, 26, 40, 225));
            } else {
                sg.setColor(new Color(12, 16, 24, 175));
            }
            sg.fill(card);

            // Row border
            sg.setStroke(new BasicStroke(1.2f));
            if (done) {
                sg.setColor(new Color(16, 235, 168, 120));
            } else if (started) {
                sg.setColor(new Color(0, 229, 255, 150));
            } else {
                sg.setColor(new Color(55, 72, 95, 90));
            }
            sg.draw(card);

            // Status icon on left
            int iconCx = leftX + 26;
            int iconCy = ry + rowH / 2;
            if (done) {
                sg.setColor(EMERALD_GLOW);
                sg.fill(new Ellipse2D.Double(iconCx - 9, iconCy - 9, 18, 18));
                sg.setColor(new Color(4, 18, 14));
                sg.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                sg.drawLine(iconCx - 4, iconCy, iconCx - 1, iconCy + 3);
                sg.drawLine(iconCx - 1, iconCy + 3, iconCx + 5, iconCy - 3);
            } else if (started) {
                double angle = elapsedSec * 6.5;
                sg.setColor(CYAN_GLOW);
                sg.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                sg.drawArc(iconCx - 8, iconCy - 8, 16, 16, (int) Math.toDegrees(angle), 240);
            } else {
                sg.setColor(new Color(85, 100, 122));
                sg.setStroke(new BasicStroke(1.5f));
                sg.draw(new Ellipse2D.Double(iconCx - 7, iconCy - 7, 14, 14));
            }

            // Sensor name & detail
            sg.setFont(FontHelper.uiFont(Font.BOLD, 14f));
            sg.setColor(done ? PLATINUM : (started ? Color.WHITE : new Color(145, 160, 180)));
            sg.drawString(item.name, leftX + 52, ry + 23);

            sg.setFont(FontHelper.uiFont(Font.PLAIN, 12f));
            sg.setColor(MUTED_TEXT);
            sg.drawString(item.detail, leftX + 52, ry + 41);

            // Right status badge
            String badge = done ? item.okBadge : (started ? "CHECKING..." : "WAITING");
            Color badgeColor = done ? EMERALD_GLOW : (started ? CYAN_GLOW : new Color(110, 124, 145));
            sg.setFont(FontHelper.monoFont(Font.BOLD, 12f));
            FontMetrics bfm = sg.getFontMetrics();
            int bw = bfm.stringWidth(badge);
            sg.setColor(badgeColor);
            sg.drawString(badge, leftX + panelW - bw - 18, ry + 32);
        }

        // Loading bar section
        sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        int barY = listY + sensorChecks.size() * (rowH + 10) + 18;
        int barH = 16;

        // Label + percentage
        sg.setFont(FontHelper.monoFont(Font.BOLD, 13f));
        String statusLabel = pct >= 100
                ? "ALL SENSORS VERIFIED — LAUNCHING MEDI TRACK AI"
                : "INITIALIZING MEDI TRACK AI SENSORS...";
        sg.setColor(pct >= 100 ? EMERALD_GLOW : PLATINUM);
        sg.drawString(statusLabel, leftX, barY - 10);

        String pctText = pct + "%";
        FontMetrics pfm = sg.getFontMetrics();
        sg.setColor(CYAN_GLOW);
        sg.drawString(pctText, leftX + panelW - pfm.stringWidth(pctText), barY - 10);

        // Loading bar track
        RoundRectangle2D track = new RoundRectangle2D.Double(leftX, barY, panelW, barH, barH, barH);
        sg.setColor(new Color(18, 26, 38));
        sg.fill(track);
        sg.setColor(new Color(42, 64, 88));
        sg.setStroke(new BasicStroke(1.2f));
        sg.draw(track);

        // Animated gradient fill
        int fillW = (int) Math.round(panelW * overallProgress);
        if (fillW > 4) {
            Shape prevClip = sg.getClip();
            RoundRectangle2D fillRect = new RoundRectangle2D.Double(leftX, barY, fillW, barH, barH, barH);
            sg.setClip(fillRect);
            sg.setPaint(new GradientPaint(leftX, barY, CYAN_GLOW, leftX + panelW, barY, EMERALD_GLOW));
            sg.fill(fillRect);

            // Moving white shimmer highlight on loading bar
            float shimmerX = (float) (leftX + ((elapsedSec * 260) % (panelW + 140)) - 70);
            sg.setPaint(new GradientPaint(
                    shimmerX - 40, barY, new Color(255, 255, 255, 0),
                    shimmerX, barY, new Color(255, 255, 255, 130), true));
            sg.fillRect((int) (shimmerX - 40), barY, 80, barH);
            sg.setClip(prevClip);
        }

        sg.dispose();
        g2.setComposite(orig);
    }

    private double computeSensorProgress() {
        double completedWeight = 0.0;
        double perItem = 1.0 / sensorChecks.size();
        for (SensorCheckItem item : sensorChecks) {
            if (elapsedSec >= item.doneSec) {
                completedWeight += perItem;
            } else if (elapsedSec > item.startSec) {
                double p = (elapsedSec - item.startSec) / (item.doneSec - item.startSec);
                completedWeight += perItem * easeOutCubic(clamp01(p));
            }
        }
        return clamp01(completedWeight);
    }

    private void paintCinematicChrome(Graphics2D g2, int w, int h) {
        Composite orig = g2.getComposite();
        // Subtle top/bottom vignette bars
        g2.setColor(new Color(0, 0, 0, 175));
        g2.fillRect(0, 0, w, 26);
        g2.fillRect(0, h - 26, w, 26);

        // Discreet Skip button in bottom-right
        int btnW = 104;
        int btnH = 28;
        int bx = w - btnW - 22;
        int by = h - btnH - 16;
        skipBounds = new RoundRectangle2D.Double(bx, by, btnW, btnH, 14, 14);

        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, skipHovered ? 0.9f : 0.45f));
        g2.setColor(skipHovered ? new Color(22, 42, 58) : new Color(12, 18, 28));
        g2.fill(skipBounds);
        g2.setColor(skipHovered ? CYAN_GLOW : new Color(75, 95, 118));
        g2.setStroke(new BasicStroke(1f));
        g2.draw(skipBounds);

        g2.setFont(FontHelper.uiFont(Font.BOLD, 11f));
        FontMetrics fm = g2.getFontMetrics();
        String label = "SKIP INTRO  >";
        g2.setColor(skipHovered ? Color.WHITE : MUTED_TEXT);
        g2.drawString(label, bx + (btnW - fm.stringWidth(label)) / 2, by + 18);

        g2.setComposite(orig);
    }

    private static int measureTrackedWidth(FontMetrics fm, String text, int trackingPx) {
        if (text.isEmpty()) {
            return 0;
        }
        int w = 0;
        for (int i = 0; i < text.length(); i++) {
            w += fm.charWidth(text.charAt(i));
            if (i < text.length() - 1) {
                w += trackingPx;
            }
        }
        return w;
    }

    private static void drawTrackedCenteredString(
            Graphics2D g2, String text, int centerX, int baselineY, int trackingPx, Paint paint) {
        FontMetrics fm = g2.getFontMetrics();
        int totalW = measureTrackedWidth(fm, text, trackingPx);
        int x = centerX - totalW / 2;
        g2.setPaint(paint);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String s = String.valueOf(c);
            g2.drawString(s, x, baselineY);
            x += fm.charWidth(c) + trackingPx;
        }
    }

    private static void enableQualityHints(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_LCD_HRGB);
        g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    private static float clamp01(float v) {
        return Math.max(0f, Math.min(1f, v));
    }

    private static double smoothstep(double edge0, double edge1, double x) {
        double t = clamp01((x - edge0) / (edge1 - edge0));
        return t * t * (3.0 - 2.0 * t);
    }

    private static double easeOutCubic(double t) {
        double u = 1.0 - clamp01(t);
        return 1.0 - u * u * u;
    }

    private static float easeInOutCubic(float t) {
        double x = clamp01(t);
        return (float) (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2);
    }
}
