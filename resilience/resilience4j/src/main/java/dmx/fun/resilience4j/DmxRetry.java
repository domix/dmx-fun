package dmx.fun.resilience4j;

import dmx.fun.CheckedSupplier;
import dmx.fun.NonFatal;
import dmx.fun.Result;
import dmx.fun.Try;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.util.Objects;
import java.util.concurrent.CompletionException;
import org.jspecify.annotations.NullMarked;

/**
 * dmx-fun adapter for Resilience4J {@link Retry}.
 *
 * <p>Executes a supplier through the configured retry policy and returns a dmx-fun type
 * instead of throwing. Configure the retry using the native Resilience4J API:
 *
 * <pre>{@code
 * RetryConfig config = RetryConfig.custom()
 *     .maxAttempts(3)
 *     .waitDuration(Duration.ofMillis(200))
 *     .retryOnException(IOException.class::isInstance)
 *     .build();
 *
 * DmxRetry retry = DmxRetry.of("my-retry", config);
 *
 * Try<Response>               r1 = retry.executeTry(() -> httpClient.get(url));
 * Result<Response, Throwable> r2 = retry.executeResult(() -> httpClient.get(url));
 * }</pre>
 */
@NullMarked
public final class DmxRetry {

    private final Retry retry;

    private DmxRetry(Retry retry) {
        this.retry = retry;
    }

    /**
     * Wraps an existing {@link Retry} instance.
     *
     * @param retry the Resilience4J retry policy to wrap
     * @return a new {@code DmxRetry} backed by the given retry policy
     */
    public static DmxRetry of(Retry retry) {
        return new DmxRetry(Objects.requireNonNull(retry, "retry"));
    }

    /**
     * Creates a new {@link Retry} from the given name and config, then wraps it.
     *
     * @param name   the retry policy name
     * @param config the retry configuration
     * @return a new {@code DmxRetry} backed by the created retry policy
     */
    public static DmxRetry of(String name, RetryConfig config) {
        return new DmxRetry(Retry.of(name, config));
    }

    /**
     * Executes the supplier through the retry policy.
     *
     * <p>Fatal throwables are never captured: if the call fails with one — per
     * {@link NonFatal}, including one reachable through the cause chain or suppressed
     * exceptions — it is rethrown via {@link NonFatal#rethrowIfFatal(Throwable)}. A fatal
     * {@link Error} propagates as is. An {@link InterruptedException} does not: it surfaces
     * as a {@link java.util.concurrent.CompletionException} that carries the original
     * failure as its cause, with the thread's interrupt flag restored, so a
     * {@code catch (InterruptedException)} around this call never sees it.
     *
     * <p>A fatal throwable also ends the retry at once, whatever the policy says: the
     * supplier is not invoked again and no wait interval is slept. An interruption is a
     * request to stop, so it is never treated as a failed attempt. The policy does not see
     * that attempt either, so it publishes no retry or error event for it.
     *
     * <p>An interruption that arrives while the policy waits between attempts is handled
     * by Resilience4J itself: it stops retrying, keeps the interrupt flag set and reports
     * the last failed attempt, which comes back as an ordinary {@code Failure}.
     *
     * @param <V>      the value type
     * @param supplier the operation to execute
     * @return {@code Success(value)} if the call eventually succeeds,
     *         {@code Failure(cause)} if all attempts are exhausted
     */
    public <V> Try<V> executeTry(CheckedSupplier<V> supplier) {
        try {
            return Try.success(retry.executeCheckedSupplier(() -> attempt(supplier)));
        } catch (FatalEscape escape) {
            throw escape.interruption;
        } catch (Throwable t) {
            NonFatal.rethrowIfFatal(t);
            return Try.failure(t);
        }
    }

    /**
     * Runs one attempt. Resilience4J retries any {@link Exception} the policy accepts, and
     * {@link NonFatal#rethrowIfFatal(Throwable)} reports an interruption as a
     * {@link CompletionException}, which the policy would count as a failed attempt. That
     * exception therefore leaves the retry loop inside an {@link Error}, the one kind of
     * throwable the loop does not handle. A fatal {@code Error} needs no help: it already
     * propagates out of the loop.
     */
    private static <V> V attempt(CheckedSupplier<V> supplier) throws Throwable {
        try {
            return supplier.get();
        } catch (Throwable t) {
            try {
                NonFatal.rethrowIfFatal(t);
            } catch (CompletionException interruption) {
                throw new FatalEscape(interruption);
            }
            throw t;
        }
    }

    /** Carries an interruption out of the Resilience4J retry loop; never leaves this class. */
    private static final class FatalEscape extends Error {

        private static final long serialVersionUID = 1L;

        private final transient CompletionException interruption;

        private FatalEscape(CompletionException interruption) {
            super(null, interruption, false, false);
            this.interruption = interruption;
        }
    }

    /**
     * Executes the supplier through the retry policy.
     *
     * <p>Fatal throwables are rethrown rather than returned as {@code Err} — see
     * {@link #executeTry(CheckedSupplier)}.
     *
     * @param <V>      the value type
     * @param supplier the operation to execute
     * @return {@code Ok(value)} if the call eventually succeeds,
     *         {@code Err(cause)} if all attempts are exhausted
     */
    public <V> Result<V, Throwable> executeResult(CheckedSupplier<V> supplier) {
        return executeTry(supplier).toResult();
    }
}
