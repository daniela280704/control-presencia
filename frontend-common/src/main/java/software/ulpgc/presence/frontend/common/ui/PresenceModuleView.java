package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/**
 * Contrato común para módulos frontend reutilizables: permite que cada módulo
 * (Fichaje, Consulta, Horarios) funcione tanto en su propia ventana independiente
 * como incrustado dentro de la aplicación unificada.
 */
public interface PresenceModuleView {

    String moduleKey();

    String moduleTitle();

    String moduleSubtitle();

    String moduleBadge();

    Color moduleAccent();

    JComponent component();

    void setHealthCallbacks(Consumer<HealthStatus> onOnline, Runnable onOffline);

    void loadInitialDataSync();

    void refreshSilently();

    void disposeModule();
}
