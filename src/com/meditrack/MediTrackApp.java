package com.meditrack;

import com.meditrack.ui.DashboardPanel;
import com.meditrack.ui.IntroSplashPanel;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Entry point for MediTrack AI desktop monitor.
 */
public class MediTrackApp {

    private static final String CARD_INTRO = "INTRO";
    private static final String CARD_DASHBOARD = "DASHBOARD";

    private final JFrame frame;
    private final CardLayout cardLayout;
    private final JPanel rootContainer;
    private final IntroSplashPanel introPanel;
    private final DashboardPanel dashboardPanel;

    public MediTrackApp() {
        frame = new JFrame("MediTrack AI — Project by Vandhana .S");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(1120, 720);
        frame.setMinimumSize(new java.awt.Dimension(960, 640));
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(Color.BLACK);

        cardLayout = new CardLayout();
        rootContainer = new JPanel(cardLayout);
        rootContainer.setBackground(Color.BLACK);

        dashboardPanel = new DashboardPanel(this::replayIntro);
        introPanel = new IntroSplashPanel(this::showDashboard);

        rootContainer.add(introPanel, CARD_INTRO);
        rootContainer.add(dashboardPanel, CARD_DASHBOARD);

        frame.setContentPane(rootContainer);
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                introPanel.stopIntro();
                dashboardPanel.stopDataStream();
            }
        });
    }

    public void launch() {
        frame.setVisible(true);
        cardLayout.show(rootContainer, CARD_INTRO);
        introPanel.startIntro();
    }

    private void showDashboard() {
        cardLayout.show(rootContainer, CARD_DASHBOARD);
        dashboardPanel.startDataStream();
    }

    private void replayIntro() {
        dashboardPanel.stopDataStream();
        cardLayout.show(rootContainer, CARD_INTRO);
        introPanel.startIntro();
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> new MediTrackApp().launch());
    }
}
