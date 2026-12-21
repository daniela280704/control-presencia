package software.ulpgc.presence.frontend.schedules;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;

/**
 * Standalone Frontend 3 Application: Schedules, Assignments, On-Call Guards & Holidays (Swing + FlatLaf).
 * Communicates exclusively through PresenceGateway (HTTP + JSON).
 */
public class SchedulesMain {

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_SCHEDULES);
            SchedulesFrame frame = new SchedulesFrame(gateway);
            frame.setVisible(true);
        });
    }
}
