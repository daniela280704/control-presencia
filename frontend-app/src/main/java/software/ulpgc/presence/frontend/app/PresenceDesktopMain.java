package software.ulpgc.presence.frontend.app;

import software.ulpgc.presence.frontend.clocking.ClockingFrame;
import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.PresenceModuleView;
import software.ulpgc.presence.frontend.common.ui.UiTheme;
import software.ulpgc.presence.frontend.monitoring.MonitoringFrame;
import software.ulpgc.presence.frontend.schedules.SchedulesFrame;

import javax.swing.*;
import java.util.List;

/**
 * Unified desktop entry point: assembles the three decoupled frontend modules
 * (Attendance Clocking, Presence Monitoring, and Schedules & Guards) inside a single window.
 * Each module remains independently runnable as a standalone application.
 */
public final class PresenceDesktopMain {

    private PresenceDesktopMain() {
    }

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_CLOCKING);
            List<PresenceModuleView> modules = List.of(
                    ClockingFrame.createModuleView(gateway),
                    MonitoringFrame.createModuleView(gateway),
                    SchedulesFrame.createModuleView(gateway)
            );
            PresenceDesktopFrame frame = new PresenceDesktopFrame(gateway, modules);
            frame.setVisible(true);
        });
    }
}
