package software.ulpgc.presence.frontend.common.command;

import javax.swing.SwingWorker;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Invocador de comandos desacoplado de las vistas Swing.
 * Ejecuta operaciones de red fuera del Event Dispatch Thread (EDT) y devuelve
 * resultados o errores de contrato en el EDT.
 */
public class CommandBus {

    private final Consumer<Throwable> errorHandler;

    public CommandBus(Consumer<Throwable> errorHandler) {
        this.errorHandler = Objects.requireNonNull(errorHandler, "errorHandler es obligatorio");
    }

    public void execute(Command command) {
        Objects.requireNonNull(command, "command es obligatorio");
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                command.execute();
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    errorHandler.accept(cause);
                }
            }
        }.execute();
    }

    public <T> void executeAsync(Supplier<T> task, Consumer<T> onSuccess) {
        Objects.requireNonNull(task, "task es obligatorio");
        Objects.requireNonNull(onSuccess, "onSuccess es obligatorio");
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return task.get();
            }

            @Override
            protected void done() {
                try {
                    T result = get();
                    onSuccess.accept(result);
                } catch (Exception ex) {
                    Throwable cause = ex.getCause() != null ? ex.getCause() : ex;
                    errorHandler.accept(cause);
                }
            }
        }.execute();
    }
}
