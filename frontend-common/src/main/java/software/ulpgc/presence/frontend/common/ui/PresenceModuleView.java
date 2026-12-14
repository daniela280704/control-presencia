package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Contrato común para módulos frontend reutilizables: permite que cada módulo
 * (Fichaje, Consulta, Horarios) funcione tanto en su propia ventana independiente
 * como incrustado en el shell unificado con navegación lateral por submódulos.
 */
public interface PresenceModuleView {

    String moduleKey();

    String moduleTitle();

    String moduleSubtitle();

    String moduleBadge();

    Color moduleAccent();

    List<String> submoduleNames();

    void selectSubmodule(int index);

    void setSubmoduleSelectionListener(IntConsumer listener);

    JComponent component();

    void setHealthCallbacks(Consumer<HealthStatus> onOnline, Runnable onOffline);

    void loadInitialDataSync();

    void refreshSilently();

    void disposeModule();
}
