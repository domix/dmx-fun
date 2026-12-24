package dmx.fun.quarkus;

import dmx.fun.NonFatal;
import dmx.fun.Result;
import dmx.fun.Try;
import dmx.fun.Validated;
import jakarta.annotation.Priority;
import jakarta.inject.Inject;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.InvocationContext;
import jakarta.transaction.TransactionManager;
import jakarta.transaction.Transactional;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * CDI interceptor that backs {@link TransactionalResult}, {@link TransactionalTry} and
 * {@link TransactionalValidated}.
 *
 * <p>Activates on any method annotated with one of them (all carry the shared
 * {@link DmxTransactionalBinding} meta-interceptor-binding, per CDI §2.7.1.1). For each
 * intercepted method the interceptor:
 * <ol>
 *   <li>Resolves the {@link Transactional.TxType} from the annotation (default REQUIRED).</li>
 *   <li>Applies the corresponding JTA propagation semantics via {@link TxExecutor}.</li>
 *   <li>Rolls back (or marks rollback-only) if the returned {@code Result} is error,
 *       {@code Try} is failure or {@code Validated} is invalid.</li>
 *   <li>Commits on success; rolls back and re-throws on any unchecked exception.</li>
 * </ol>
 *
 * <p>A checked exception from the method also rolls back, and is thrown wrapped in a
 * {@link RuntimeException}. If it is, or was caused by, an {@link InterruptedException}, the
 * thread's interrupt flag is restored once the transaction has completed.
 *
 * <p>This interceptor is registered automatically when the {@code fun-quarkus-deployment}
 * module is on the build classpath. No manual {@code @EnableInterceptors} or
 * {@code beans.xml} registration is required in a standard Quarkus application.
 *
 * @see TransactionalResult
 * @see TransactionalTry
 * @see TransactionalValidated
 */
@NullMarked
@DmxTransactionalBinding
@Interceptor
@Priority(Interceptor.Priority.APPLICATION + 100)
public class TransactionalDmxInterceptor {

    private final TxExecutor executor;

    @Inject
    TransactionalDmxInterceptor(TransactionManager transactionManager) {
        this.executor = new TxExecutor(transactionManager);
    }

    /**
     * Wraps the intercepted method invocation in a JTA transaction, rolling back (or marking
     * rollback-only when joining an existing transaction) when the returned {@link Result} is
     * error, {@link Try} is failure or {@link Validated} is invalid. Any other return value
     * commits.
     *
     * @param ctx the invocation context; must not be {@code null}
     * @return the value returned by the intercepted method
     * @throws Exception if the intercepted method throws, after rolling back the transaction
     */
    @AroundInvoke
    public Object intercept(InvocationContext ctx) throws Exception {
        var txType = resolveTxType(ctx);
        var wrapped = new AtomicReference<@Nullable Exception>();
        try {
            return executor.execute(() -> {
                try {
                    return ctx.proceed();
                } catch (RuntimeException e) {
                    throw e;
                } catch (Exception e) {
                    wrapped.set(e);
                    throw new RuntimeException(e);
                }
            }, returnValue -> {
                if (returnValue instanceof Result<?, ?> r) {
                    return r.isError();
                }
                if (returnValue instanceof Try<?> t) {
                    return t.isFailure();
                }
                if (returnValue instanceof Validated<?, ?> v) {
                    return v.isInvalid();
                }
                return false;
            }, txType);
        } finally {
            // Only now: with the flag set earlier, the rollback would run on an interrupted thread.
            var cause = wrapped.get();
            if (cause != null) {
                NonFatal.restoreInterruptIfPresent(cause);
            }
        }
    }

    private static Transactional.TxType resolveTxType(InvocationContext ctx) {
        // Method-level annotations take precedence over class-level.
        var resultAnn = ctx.getMethod().getAnnotation(TransactionalResult.class);
        if (resultAnn != null) {
            return resultAnn.value();
        }

        var tryAnn = ctx.getMethod().getAnnotation(TransactionalTry.class);
        if (tryAnn != null) {
            return tryAnn.value();
        }

        var validatedAnn = ctx.getMethod().getAnnotation(TransactionalValidated.class);
        if (validatedAnn != null) {
            return validatedAnn.value();
        }

        // Fall back to the declaring class (supports class-level annotations).
        var declaring = ctx.getMethod().getDeclaringClass();
        resultAnn = declaring.getAnnotation(TransactionalResult.class);
        if (resultAnn != null) {
            return resultAnn.value();
        }

        tryAnn = declaring.getAnnotation(TransactionalTry.class);
        if (tryAnn != null) {
            return tryAnn.value();
        }

        validatedAnn = declaring.getAnnotation(TransactionalValidated.class);
        if (validatedAnn != null) {
            return validatedAnn.value();
        }

        return Transactional.TxType.REQUIRED;
    }
}
