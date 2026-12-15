package dmx.fun.resilience4j;

import dmx.fun.CheckedSupplier;
import dmx.fun.NonFatal;
import dmx.fun.Result;
import dmx.fun.Try;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;

/**
 * dmx-fun adapter for Resilience4J {@link CircuitBreaker}.
 *
 * <p>Executes a supplier through the circuit breaker and returns a dmx-fun type instead of
 * throwing. Configure the circuit breaker using the native Resilience4J API:
 *
 * <pre>{@code
 * DmxCircuitBreaker cb = DmxCircuitBreaker.of("orders", CircuitBreakerConfig.ofDefaults());
 *
 * Try<Response>                               r1 = cb.executeTry(() -> orderService.place(cmd));
 * Result<Response, Throwable>                 r2 = cb.executeResult(() -> orderService.place(cmd));
 * Result<Response, CallNotPermittedException> r3 = cb.executeResultTyped(() -> orderService.place(cmd));
 * }</pre>
 */
@NullMarked
public final class DmxCircuitBreaker {

    private final CircuitBreaker circuitBreaker;

    private DmxCircuitBreaker(CircuitBreaker circuitBreaker) {
        this.circuitBreaker = circuitBreaker;
    }

    /**
     * Wraps an existing {@link CircuitBreaker} instance.
     *
     * @param circuitBreaker the Resilience4J circuit breaker to wrap
     * @return a new {@code DmxCircuitBreaker} backed by the given circuit breaker
     */
    public static DmxCircuitBreaker of(CircuitBreaker circuitBreaker) {
        return new DmxCircuitBreaker(Objects.requireNonNull(circuitBreaker, "circuitBreaker"));
    }

    /**
     * Creates a new {@link CircuitBreaker} from the given name and config, then wraps it.
     *
     * @param name   the circuit breaker name
     * @param config the circuit breaker configuration
     * @return a new {@code DmxCircuitBreaker} backed by the created circuit breaker
     */
    public static DmxCircuitBreaker of(String name, CircuitBreakerConfig config) {
        return new DmxCircuitBreaker(CircuitBreaker.of(name, config));
    }

    /**
     * Executes the supplier through the circuit breaker.
     *
     * <p>Fatal throwables are never captured: if the call fails with one — per
     * {@link NonFatal}, including one reachable through the cause chain or suppressed
     * exceptions — it is rethrown via {@link NonFatal#rethrowIfFatal(Throwable)}. A fatal
     * {@link Error} propagates as is. An {@link InterruptedException} does not: it surfaces
     * as a {@link java.util.concurrent.CompletionException} that carries the original
     * failure as its cause, with the thread's interrupt flag restored, so a
     * {@code catch (InterruptedException)} around this call never sees it.
     *
     * @param <V>      the value type
     * @param supplier the operation to execute
     * @return {@code Success(value)} on success,
     *         {@code Failure(CallNotPermittedException)} when the circuit is open,
     *         or {@code Failure(cause)} when the call itself fails
     */
    public <V> Try<V> executeTry(CheckedSupplier<V> supplier) {
        try {
            return Try.success(circuitBreaker.executeCheckedSupplier(supplier::get));
        } catch (Throwable t) {
            NonFatal.rethrowIfFatal(t);
            return Try.failure(t);
        }
    }

    /**
     * Executes the supplier through the circuit breaker.
     *
     * <p>Fatal throwables are rethrown rather than returned as {@code Err} — see
     * {@link #executeTry(CheckedSupplier)}.
     *
     * @param <V>      the value type
     * @param supplier the operation to execute
     * @return {@code Ok(value)} on success,
     *         {@code Err(CallNotPermittedException)} when the circuit is open,
     *         or {@code Err(cause)} when the call itself fails
     */
    public <V> Result<V, Throwable> executeResult(CheckedSupplier<V> supplier) {
        return executeTry(supplier).toResult();
    }

    /**
     * Executes the supplier through the circuit breaker, surfacing circuit-open rejections
     * as a typed error.
     *
     * <p>A checked exception from the call is rethrown wrapped in a
     * {@link RuntimeException}; if it is, or was caused by, an
     * {@link InterruptedException}, the current thread's interrupt flag is restored
     * before the wrap.
     *
     * @param <V>      the value type
     * @param supplier the operation to execute
     * @return {@code Ok(value)} on success,
     *         {@code Err(CallNotPermittedException)} when the circuit is open;
     *         other exceptions from the call propagate as unchecked
     */
    public <V> Result<V, CallNotPermittedException> executeResultTyped(CheckedSupplier<V> supplier) {
        try {
            return Result.ok(circuitBreaker.executeCheckedSupplier(supplier::get));
        } catch (CallNotPermittedException e) {
            return Result.err(e);
        } catch (RuntimeException e) {
            throw e;
        } catch (Error e) {
            throw e;
        } catch (Throwable t) {
            throw Unchecked.wrap(t);
        }
    }
}
