package dmx.fun.quarkus;

import dmx.fun.Validated;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.TransactionManager;
import java.util.Objects;
import java.util.function.Supplier;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * CDI bean that executes a {@link Validated}-returning action inside a JTA-managed
 * transaction, automatically rolling back when the result is invalid.
 *
 * <p>Quarkus's {@code @Transactional} rolls back only when an unchecked exception
 * escapes the annotated method. Since {@code Validated<E, A>} captures a validation
 * failure as a return value, no exception escapes, and the transaction commits even when
 * invalid — silently persisting partial writes. {@code TxValidated} solves this by inspecting
 * the returned {@code Validated}: if {@link Validated#isInvalid()} is {@code true}, the
 * transaction is rolled back before returning.
 *
 * <h2>Quick start</h2>
 * <pre>{@code
 * @ApplicationScoped
 * public class RegistrationService {
 *     @Inject TxValidated tx;
 *
 *     public Validated<NonEmptyList<String>, User> register(RegistrationRequest req) {
 *         return tx.execute(() ->
 *             validateName(req)
 *                 .combine(validateEmail(req), NonEmptyList::concat, UserDraft::new)
 *                 .flatMap(this::persistUser)
 *         );
 *     }
 * }
 * }</pre>
 *
 * @see TxResult
 * @see TxTry
 * @see TransactionalValidated
 */
@NullMarked
@ApplicationScoped
public class TxValidated {

    private final @Nullable TxExecutor executor;

    @Inject
    TxValidated(TransactionManager transactionManager) {
        this.executor = new TxExecutor(transactionManager);
    }

    /** Required by CDI to generate the proxy subclass; not meant to be called. */
    protected TxValidated() {
        this.executor = null;
    }

    /**
     * Executes {@code action} inside a new JTA transaction.
     *
     * <p>The transaction commits if the action returns {@link Validated#isValid()}.
     * The transaction is rolled back when:
     * <ul>
     *   <li>the action returns {@link Validated#isInvalid()}, or</li>
     *   <li>the action throws an unchecked exception (propagates to the caller).</li>
     * </ul>
     *
     * @param <E>    the error type
     * @param <A>    the valid value type
     * @param action the transactional action; must not be {@code null} and must not return
     *               {@code null}
     * @return the {@link Validated} returned by {@code action}
     * @throws NullPointerException if {@code action} is {@code null} or returns {@code null}
     */
    public <E, A> Validated<E, A> execute(Supplier<Validated<E, A>> action) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(executor, "executor");
        return executor.execute(action, Validated::isInvalid);
    }

    /**
     * Executes {@code action} in a brand-new JTA transaction (REQUIRES_NEW semantics),
     * suspending any currently active transaction first and resuming it afterwards.
     *
     * @param <E>    the error type
     * @param <A>    the valid value type
     * @param action the transactional action; must not be {@code null} and must not return
     *               {@code null}
     * @return the {@link Validated} returned by {@code action}
     * @throws NullPointerException if {@code action} is {@code null} or returns {@code null}
     */
    public <E, A> Validated<E, A> executeNew(Supplier<Validated<E, A>> action) {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(executor, "executor");
        return executor.executeNew(action, Validated::isInvalid);
    }
}
