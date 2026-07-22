package sk.taskmanagement.andrejtoth.common.error;

/**
 * Požadovaná entita (napr. používateľ alebo úloha podľa id) neexistuje. Mapuje sa na 404.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
