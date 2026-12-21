package software.ulpgc.presence.frontend.common.command;

import javax.swing.SwingWorker;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Command invoker decoupled from Swing views.
 * Executes network operations off the Event Dispatch Thread (EDT) and delivers
 * results or API contract errors back on the EDT.
 */
public class CommandBus {

    private final Consumer<Throwable> errorHandler;

    public CommandBus(Consumer<Throwable> errorHandler) {
        this.errorHandler = Objects.requireNonNull(errorHandler, "errorHandler is required");
    }

    public void execute(Command command) {
        Objects.requireNonNull(command, "command is required");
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
        Objects.requireNonNull(task, "task is required");
        Objects.requireNonNull(onSuccess, "onSuccess is required");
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
