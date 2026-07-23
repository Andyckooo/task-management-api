package sk.taskmanagement.andrejtoth.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Zapíše na koniec každého HTTP requestu jeden riadok so zhrnutím: metóda, URI, výsledný
 * status a trvanie. Zároveň každému requestu priradí korelačné ID a vloží ho do
 * {@link MDC}, takže sa cez logovací vzor ({@code application.yml}, {@code logging.pattern.level})
 * objaví na <em>každom</em> riadku logu daného requestu — vrátane logov z hlbších vrstiev.
 *
 * <p><strong>Beží ako úplne prvý filter</strong> ({@link Ordered#HIGHEST_PRECEDENCE}), teda
 * ešte pred filter chainom Spring Security (ten sa registruje na poradí {@code -100}). Dôvody:
 * <ul>
 *   <li>trvanie zahŕňa aj čas strávený v bezpečnostných filtroch,</li>
 *   <li>zalogujú sa aj requesty zamietnuté v filter chaine (401/402/403), ktoré by filter
 *       bežiaci <em>za</em> security nikdy nevidel — tie sa vybavia skôr, než by sa k nemu dostali,</li>
 *   <li>korelačné ID je v MDC už v momente, keď {@code RestAuthenticationEntryPoint} /
 *       {@code RestAccessDeniedHandler} logujú svoje chyby.</li>
 * </ul>
 *
 * <p><strong>Korelačné ID generujeme sami</strong> (náhodné UUID) a klientsky hlavičkový vstup
 * <em>zámerne nepreberáme</em>: služba nemá upstream tracing, takže by to neprinieslo hodnotu, a
 * dôverovať cudzej hodnote by otvorilo dvere log-injection útoku (CRLF v hlavičke = podvrhnutý
 * riadok logu). ID vraciame klientovi v hlavičke {@code X-Correlation-Id}, aby ho vedel uviesť
 * pri hlásení chyby.
 *
 * <p><strong>Logujeme len metódu, URI, status a trvanie</strong> — nikdy nie hlavičky ani telo
 * requestu. Heslo chodí v tele a JWT v hlavičke {@code Authorization}; ich zalogovanie by
 * porušilo bezpečnostné pravidlo 6 (CLAUDE.md). Query string do URI nezahŕňame z rovnakej
 * opatrnosti — pre výpis logu netreba a nemá tam čo unikať.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestLoggingFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RequestLoggingFilter.class);

    static final String CORRELATION_ID_HEADER = "X-Correlation-Id";
    static final String CORRELATION_ID_MDC_KEY = "correlationId";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String correlationId = UUID.randomUUID().toString();
        MDC.put(CORRELATION_ID_MDC_KEY, correlationId);
        response.setHeader(CORRELATION_ID_HEADER, correlationId);

        long startNanos = System.nanoTime();
        try {
            filterChain.doFilter(request, response);
        } finally {
            long durationMs = (System.nanoTime() - startNanos) / 1_000_000;
            log.info("{} {} -> {} ({} ms)",
                    request.getMethod(), request.getRequestURI(), response.getStatus(), durationMs);
            // Vlákno sa v poole recykluje — bez odstránenia by ID pretieklo do ďalšieho requestu.
            MDC.remove(CORRELATION_ID_MDC_KEY);
        }
    }
}
