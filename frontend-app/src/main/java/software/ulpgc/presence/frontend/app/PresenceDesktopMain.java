package software.ulpgc.presence.frontend.app;

import software.ulpgc.presence.frontend.common.adapter.http.HttpPresenceGateway;
import software.ulpgc.presence.frontend.common.config.FrontendConfig;
import software.ulpgc.presence.frontend.common.port.PresenceGateway;
import software.ulpgc.presence.frontend.common.ui.PresenceModuleView;
import software.ulpgc.presence.frontend.common.ui.UiTheme;
import software.ulpgc.presence.frontend.consulta.ConsultaFrame;
import software.ulpgc.presence.frontend.fichaje.FichajeFrame;
import software.ulpgc.presence.frontend.horarios.HorariosFrame;

import javax.swing.*;
import java.util.List;

/**
 * Punto de entrada unificado: ensambla en una única ventana los 3 módulos frontend
 * desacoplados (Registro de Asistencia, Consulta e Incidencias, Horarios y Guardias).
 * Cada módulo sigue siendo también ejecutable de forma totalmente independiente.
 */
public final class PresenceDesktopMain {

    private PresenceDesktopMain() {
    }

    public static void main(String[] args) {
        FrontendConfig config = FrontendConfig.fromArgsAndEnvironment(args);
        PresenceGateway gateway = new HttpPresenceGateway(config.apiBaseUrl());

        SwingUtilities.invokeLater(() -> {
            UiTheme.install(UiTheme.ACCENT_FICHAJE);
            List<PresenceModuleView> modules = List.of(
                    FichajeFrame.createModuleView(gateway),
                    ConsultaFrame.createModuleView(gateway),
                    HorariosFrame.createModuleView(gateway)
            );
            PresenceDesktopFrame frame = new PresenceDesktopFrame(gateway, modules);
            frame.setVisible(true);
        });
    }
}
