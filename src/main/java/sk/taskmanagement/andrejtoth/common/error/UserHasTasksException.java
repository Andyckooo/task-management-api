package sk.taskmanagement.andrejtoth.common.error;

/**
 * Mazanie usera, ktorý vlastní úlohy (R2). Namiesto kaskádového mazania sa dáta majú
 * ticho nestrácať — mapuje sa na 409, aby klient vedel, že najprv treba tasky preradiť.
 */
public class UserHasTasksException extends RuntimeException {

    public UserHasTasksException(String message) {
        super(message);
    }
}
