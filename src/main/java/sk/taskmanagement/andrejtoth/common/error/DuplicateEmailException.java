package sk.taskmanagement.andrejtoth.common.error;

/**
 * Email je už použitý iným účtom (kontrola pri registrácii aj pri update usera — R3).
 * Mapuje sa na 409, aby unikátny constraint v DB nespadol ako neošetrená 500.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
