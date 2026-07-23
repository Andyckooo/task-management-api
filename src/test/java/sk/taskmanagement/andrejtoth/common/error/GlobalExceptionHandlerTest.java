package sk.taskmanagement.andrejtoth.common.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

/**
 * Fallback vetva jednotného chybového kontraktu (bezpečnostné pravidlo 6): neošetrená výnimka
 * nesmie klientovi poslať stacktrace ani vlastnú hlášku.
 *
 * <p>Testuje sa priamym volaním handlera, nie cez HTTP: vyrobiť skutočnú 500 z integračného
 * testu by znamenalo podstrčiť do kontextu zámerne rozbitý bean, a teda druhý aplikačný kontext
 * (a s ním druhý databázový kontajner) kvôli jedinej asercii. Handler je pritom obyčajná
 * metóda — jej priame zavolanie overí presne to isté.
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void unexpectedExceptionReturnsGenericMessageWithoutLeakingDetails() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tasks/1");
        // Typická „úniková" výnimka: nesie schému, názvy stĺpcov aj fragment SQL.
        Exception leaky = new IllegalStateException(
                "ERROR: column users.password does not exist; SQL [select u.password from users u]");

        ResponseEntity<ErrorResponse> response = handler.handleUnexpected(leaky, request);
        ErrorResponse body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(body).isNotNull();
        assertThat(body.message()).isEqualTo("An unexpected error occurred");
        // Ani hláška, ani žiadne iné pole nesmie preniesť detail výnimky ku klientovi.
        assertThat(body.toString())
                .doesNotContain("users.password")
                .doesNotContain("select")
                .doesNotContain("IllegalStateException");
        assertThat(body.status()).isEqualTo(500);
        assertThat(body.path()).isEqualTo("/api/tasks/1");
        assertThat(body.validationErrors()).isEmpty();
    }

    /**
     * Poistka pre unique/FK constrainty, ktoré service vrstva nestihla predbežne skontrolovať.
     * Hláška je generická z rovnakého dôvodu — správa z databázy vie obsahovať meno constraintu
     * aj hodnotu, ktorá kolidovala.
     */
    @Test
    void dataIntegrityViolationIsConflictWithoutDatabaseDetails() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/register");
        var violation = new DataIntegrityViolationException(
                "duplicate key value violates unique constraint \"uk_users_email\"",
                new SQLException("Detail: Key (email)=(jana@example.test) already exists."));

        ResponseEntity<ErrorResponse> response = handler.handleDataIntegrityViolation(violation, request);
        ErrorResponse body = response.getBody();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(body).isNotNull();
        assertThat(body.message()).isEqualTo("Request conflicts with existing data");
        assertThat(body.toString())
                .doesNotContain("uk_users_email")
                .doesNotContain("jana@example.test");
    }

    /**
     * Bezpečnostné pravidlo 8: hláška pri neúspešnom logine je konštanta, nie
     * {@code exception.getMessage()} — inak by prípadná zmena správania v Spring Security
     * (napr. vypnuté {@code hideUserNotFoundExceptions}) potichu začala prezrádzať, ktoré
     * emaily sú registrované.
     */
    @Test
    void authenticationFailureMessageIsIndependentOfTheException() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/auth/login");

        String badPassword = handler
                .handleAuthentication(new BadCredentialsException("Bad credentials"), request)
                .getBody()
                .message();
        String unknownUser = handler
                .handleAuthentication(new UsernameNotFoundException("No user with email jana@example.test"), request)
                .getBody()
                .message();

        assertThat(badPassword).isEqualTo(unknownUser).isEqualTo("Invalid email or password");
        assertThat(unknownUser).doesNotContain("jana@example.test");
    }
}
