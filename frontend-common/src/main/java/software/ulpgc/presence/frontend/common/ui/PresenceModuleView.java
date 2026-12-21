package software.ulpgc.presence.frontend.common.ui;

import software.ulpgc.presence.frontend.common.port.GatewayPayloads.HealthStatus;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/**
 * Common contract for reusable frontend modules: allows each module
 * (Clocking, Monitoring, Schedules) to run either in its own standalone window
 * or embedded in the unified shell with sidebar submodule navigation.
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
