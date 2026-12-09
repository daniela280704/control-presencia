package software.ulpgc.presence.frontend.fichaje;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;

/**
 * Aplicación Frontend 1 (independiente): Terminal de Registro de Asistencia (Swing + FlatLaf).
 * Se comunica exclusivamente mediante PresenceGateway (HTTP + JSON).
 */
public class FichajeMain {

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_FICHAJE);
            FichajeFrame frame = new FichajeFrame(gateway);
            frame.setVisible(true);
        });
    }
}
