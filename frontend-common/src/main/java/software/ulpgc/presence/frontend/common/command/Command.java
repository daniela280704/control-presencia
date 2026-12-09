package software.ulpgc.presence.frontend.common.command;

/**
 * Patrón Command (IS2 - Tema 11): encapsula una acción de la interfaz de usuario
 * como un objeto ejecutable, cumpliendo el principio Abierto/Cerrado (OCP).
 */
@FunctionalInterface
public interface Command {
    void execute();
}
