package software.ulpgc.presence.frontend.common.command;

/**
 * Command pattern (IS2 - Topic 11): encapsulates a user interface action
 * as an executable object, adhering to the Open/Closed Principle (OCP).
 */
@FunctionalInterface
public interface Command {
    void execute();
}
