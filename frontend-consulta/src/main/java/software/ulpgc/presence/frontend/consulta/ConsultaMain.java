package software.ulpgc.presence.frontend.consulta;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.UiTheme;

import javax.swing.*;

/**
 * Aplicación Frontend 2 (independiente): Consulta de Presencia, Periodos, Incidencias y Auditoría (Swing + FlatLaf).
 * Se comunica exclusivamente mediante PresenceGateway (HTTP + JSON).
 */
public class ConsultaMain {

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_CONSULTA);
            ConsultaFrame frame = new ConsultaFrame(gateway);
            frame.setVisible(true);
        });
    }
}
