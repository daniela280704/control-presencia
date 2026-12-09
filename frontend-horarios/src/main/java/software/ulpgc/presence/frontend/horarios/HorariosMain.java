package software.ulpgc.presence.frontend.horarios;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;

/**
 * Aplicación Frontend 3 (independiente): Definición de Horarios, Asignaciones, Guardias y Festivos (Swing + FlatLaf).
 * Se comunica exclusivamente mediante PresenceGateway (HTTP + JSON).
 */
public class HorariosMain {

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_HORARIOS);
            HorariosFrame frame = new HorariosFrame(gateway);
            frame.setVisible(true);
        });
    }
}
