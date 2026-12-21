package software.ulpgc.presence.frontend.clocking;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;

/**
 * Standalone Frontend 1 Application: Attendance Clocking Terminal (Swing + FlatLaf).
 * Communicates exclusively through PresenceGateway (HTTP + JSON).
 */
public class ClockingMain {

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_CLOCKING);
            ClockingFrame frame = new ClockingFrame(gateway);
            frame.setVisible(true);
        });
    }
}
