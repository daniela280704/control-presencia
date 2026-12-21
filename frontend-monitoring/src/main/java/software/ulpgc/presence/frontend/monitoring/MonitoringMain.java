package software.ulpgc.presence.frontend.monitoring;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;

/**
 * Standalone Frontend 2 Application: Presence Monitoring, Periods, Incidents & Audit (Swing + FlatLaf).
 * Communicates exclusively through PresenceGateway (HTTP + JSON).
 */
public class MonitoringMain {

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_MONITORING);
            MonitoringFrame frame = new MonitoringFrame(gateway);
            frame.setVisible(true);
        });
    }
}
