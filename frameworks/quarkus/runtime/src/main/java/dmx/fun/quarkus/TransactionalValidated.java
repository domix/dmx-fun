package dmx.fun.quarkus;

import dmx.fun.Validated;
import jakarta.enterprise.util.Nonbinding;
import jakarta.interceptor.InterceptorBinding;
import jakarta.transaction.Transactional;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Declarative transaction annotation for methods that return {@link Validated}.
 *
 * <p>When applied to a CDI bean method, {@link TransactionalDmxInterceptor} intercepts
 * the call and wraps the body in a JTA transaction. The transaction commits when the
 * method returns {@link Validated#isValid()} and rolls back when it returns
 * {@link Validated#isInvalid()} or when an unchecked exception escapes.
 *
 * <h2>Quick start</h2>
 * <pre>{@code
 * @ApplicationScoped
 * public class RegistrationService {
 *
 *     @TransactionalValidated
 *     public Validated<NonEmptyList<String>, User> register(RegistrationRequest req) {
 *         return validateName(req)
 *             .combine(validateEmail(req), NonEmptyList::concat, UserDraft::new)
 *             .flatMap(this::persistUser);
 *     }
 *
 *     // Always start a fresh transaction, independent of any outer one.
 *     @TransactionalValidated(Transactional.TxType.REQUIRES_NEW)
 *     public Validated<String, AuditEntry> audit(Event event) { ... }
 * }
 * }</pre>
 *
 * <h2>Transaction semantics</h2>
 * <ul>
 *   <li>{@link Transactional.TxType#REQUIRED} (default) — join an existing transaction or
 *       begin a new one.</li>
 *   <li>{@link Transactional.TxType#REQUIRES_NEW} — always suspend any active transaction
 *       and begin a fresh one; the new transaction commits or rolls back independently.</li>
 *   <li>{@link Transactional.TxType#MANDATORY} — require an active transaction; throw
 *       {@link jakarta.transaction.TransactionalException} if none exists.</li>
 *   <li>{@link Transactional.TxType#SUPPORTS} — join an active transaction if present;
 *       otherwise execute without one.</li>
 *   <li>{@link Transactional.TxType#NOT_SUPPORTED} — suspend any active transaction and
 *       execute without one; resume it afterwards.</li>
 *   <li>{@link Transactional.TxType#NEVER} — throw
 *       {@link jakarta.transaction.TransactionalException} if a transaction is active.</li>
 * </ul>
 *
 * @see TransactionalResult
 * @see TransactionalTry
 * @see TransactionalDmxInterceptor
 */
@DmxTransactionalBinding
@InterceptorBinding
@Inherited
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface TransactionalValidated {

    /**
     * The transaction propagation type.
     *
     * <p>Marked {@link Nonbinding} so that CDI selects the same interceptor regardless
     * of the chosen {@link Transactional.TxType}; the interceptor reads the value at runtime.
     *
     * @return the propagation type; defaults to {@link Transactional.TxType#REQUIRED}
     */
    @Nonbinding Transactional.TxType value() default Transactional.TxType.REQUIRED;
}
