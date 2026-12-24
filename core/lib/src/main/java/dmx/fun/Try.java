package dmx.fun;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collector;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.time.Duration;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Gatherer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;


/**
 * A monadic type that represents a computation that may either result in a value
 * ({@link Success}) or throw an exception ({@link Failure}).
 *
 * <p>This interface is {@link NullMarked}: all methods return non-null values by
 * default. The sole exception is {@link #getOrNull()}, which may return {@code null}
 * for two distinct reasons:
 * <ol>
 *   <li>This instance is a {@link Failure} — no value is present.</li>
 *   <li>This instance is a {@link Success} whose value is {@code null}, as produced
 *       by {@link #run(CheckedRunnable) Try.run(...)} which yields
 *       {@code Success(null)} on a successful void side-effect.</li>
 * </ol>
 *
 * <p>{@code Success(null)} is a valid and intentional state. Callers that need to
 * distinguish "succeeded with null" from "failed" should use {@link #isSuccess()},
 * {@link #fold(java.util.function.Function, java.util.function.Function) fold()},
 * or {@link #get()} rather than {@link #getOrNull()}.
 *
 * <p>This deliberate asymmetry — {@code Try.Success} accepting {@code null} while
 * {@code Result.Ok} rejects it — is documented in
 * <a href="https://domix.github.io/dmx-fun/adr/adr-004-null-in-try-vs-result/">
 * ADR-004 — Try&lt;V&gt; allows Success(null); Result.Ok rejects null</a>.
 *
 * @param <Value> the type of the successful value
 */
@NullMarked
public sealed interface Try<Value> permits Try.Success, Try.Failure {

    /**
     * Represents a successful computation result within the Try monad pattern.
     * Encapsulates a value of type {@code Value}, indicating the computation succeeded
     * without any errors or exceptions.
     *
     * @param value   the successful result of the computation
     * @param <Value> the type of the value being encapsulated
     */
    record Success<Value>(Value value) implements Try<Value> {
    }

    /**
     * Represents a computational failure within a context that implements the
     * {@link Try} interface. This class encapsulates a {@link Throwable} indicating
     * the cause of the failure.
     *
     * @param cause   the exception that caused the failure; must not be null
     * @param <Value> the type of the value that would have been produced if the
     *                computation had succeeded
     */
    record Failure<Value>(Throwable cause) implements Try<Value> {
        /**
         * Compact canonical constructor — validates that {@code cause} is non-null.
         *
         * @throws NullPointerException if {@code cause} is {@code null}
         */
        public Failure {
            Objects.requireNonNull(cause, "Failure cause must not be null");
        }
    }

    /**
     * Creates a successful {@code Try} instance containing the provided value.
     *
     * @param <V>   the type of the value contained in the {@code Try} instance
     * @param value the value to be wrapped in a successful {@code Try} instance
     * @return a {@code Try} instance representing a successful computation containing the given value
     */
    static <V> Try<V> success(V value) {
        return new Success<>(value);
    }

    /**
     * Creates a {@code Try} instance representing a failure with the given cause.
     *
     * @param <V>   the type of the value that would have been returned in case of success
     * @param cause the throwable that caused the failure; must not be null
     * @return a {@code Try} instance representing the failure
     */
    static <V> Try<V> failure(Throwable cause) {
        return new Failure<>(cause);
    }

    /**
     * Creates a {@code Try} instance by executing the given {@code CheckedSupplier}.
     * If the supplier executes successfully, a {@code Try} containing the result is returned.
     * If an exception is thrown during execution, a {@code Try} containing the throwable is returned.
     *
     * @param supplier the {@code CheckedSupplier} to execute
     * @param <V>      the type of the result supplied by the {@code CheckedSupplier}
     * @return a {@code Try} instance representing either a success with the supplied value
     * or a failure with the thrown exception
     */
    static <V> Try<V> of(CheckedSupplier<? extends V> supplier) {
        try {
            return success(supplier.get());
        } catch (Throwable t) {
            return failure(t);
        }
    }

    /**
     * Creates a {@code Try} from a potentially {@code null} value.
     *
     * <p>If {@code value} is non-null, returns {@code Success(value)}.
     * If {@code value} is {@code null}, returns {@code Failure} using the supplied exception —
     * the {@code exceptionSupplier} is only called when {@code value} is {@code null}.
     *
     * <p>This factory is a convenient alternative to the two-step
     * {@code Try.fromOptional(Optional.ofNullable(value), exceptionSupplier)} pattern when
     * working with APIs that return {@code null} instead of throwing.
     *
     * <p>Example:
     * <pre>{@code
     * // Legacy API that returns null on failure
     * Try<Connection> t = Try.ofNullable(
     *     pool.borrowConnection(),
     *     () -> new NoSuchElementException("no connections available")
     * );
     * }</pre>
     *
     * @param <V>               the value type
     * @param value             the potentially {@code null} value
     * @param exceptionSupplier a supplier for the throwable used when {@code value} is {@code null};
     *                          must not be {@code null} and must not return {@code null}
     * @return {@code Success(value)} if {@code value} is non-null, or
     *         {@code Failure(exceptionSupplier.get())} if {@code value} is {@code null}
     * @throws NullPointerException if {@code exceptionSupplier} is {@code null} or returns {@code null}
     */
    static <V> Try<V> ofNullable(@Nullable V value, Supplier<? extends Throwable> exceptionSupplier) {
        Objects.requireNonNull(exceptionSupplier, "exceptionSupplier");
        if (value != null) {
            return Try.success(value);
        }
        return Try.failure(
            Objects.requireNonNull(exceptionSupplier.get(), "exceptionSupplier returned null")
        );
    }

    /**
     * Executes the provided {@code CheckedRunnable} and returns a {@code Try} instance
     * representing the outcome of the execution.
     *
     * <p><b>Note on null value:</b> On success the returned {@code Try<Void>} wraps {@code null}
     * as its value (since {@code Void} has no instances). This means that converting the result
     * via {@link #toOption()} will always return {@link Option#none()} — use {@link #isSuccess()}
     * or {@link #fold(java.util.function.Function, java.util.function.Function) fold()} instead
     * to observe the outcome of a {@code run()} call.
     *
     * @param runnable the {@code CheckedRunnable} to be executed
     * @return a {@code Try<Void>} representing the success or failure of the execution.
     * On success, its value is {@code null}; on failure, it contains the thrown exception.
     */
    static Try<Void> run(CheckedRunnable runnable) {
        try {
            runnable.run();
            return success(null);
        } catch (Throwable t) {
            return failure(t);
        }
    }

    /**
     * Executes {@code supplier} on a virtual thread and returns the result as a {@code Try}.
     * If the operation does not complete within {@code timeout}, the virtual thread is
     * interrupted and a {@code Failure} containing a {@link TimeoutException} is returned.
     *
     * <p>The {@link TimeoutException} message includes the configured duration in nanoseconds,
     * e.g. {@code "Operation timed out after 500000000ns"}. Nanosecond precision is used so
     * that sub-millisecond timeouts are honoured without truncation.
     *
     * <p><b>Requires Java 21+</b> (virtual threads). The decision to use
     * {@code Thread.ofVirtual()} over a platform-thread {@code ExecutorService} or a shared
     * {@code CompletableFuture} pool is documented in
     * <a href="https://domix.github.io/dmx-fun/adr/adr-013-try-with-timeout-virtual-threads/">
     * ADR-013 — Try.withTimeout uses virtual threads (Thread.ofVirtual())</a>.
     *
     * <p>Example:
     * <pre>{@code
     * Try<Response> result = Try.withTimeout(
     *     Duration.ofSeconds(5),
     *     () -> httpClient.get(url)
     * );
     * }</pre>
     *
     * @param <V>      the type of the result supplied
     * @param timeout  the maximum time to wait; must not be {@code null}
     * @param supplier the computation to run; must not be {@code null}
     * @return {@code Success(value)} if the computation completes within the timeout,
     *         {@code Failure(TimeoutException)} if the timeout is exceeded,
     *         or {@code Failure(cause)} if the computation itself throws before the timeout
     * @throws NullPointerException if {@code timeout} or {@code supplier} is {@code null}
     */
    static <V> Try<V> withTimeout(Duration timeout, CheckedSupplier<? extends V> supplier) {
        Objects.requireNonNull(timeout, "timeout");
        Objects.requireNonNull(supplier, "supplier");

        FutureTask<V> task = new FutureTask<>(supplier::get);
        Thread thread = Thread.ofVirtual().start(task);

        try {
            return success(task.get(timeout.toNanos(), TimeUnit.NANOSECONDS));
        } catch (TimeoutException e) {
            thread.interrupt();
            task.cancel(true);
            return failure(new TimeoutException("Operation timed out after " + timeout.toNanos() + "ns"));
        } catch (ExecutionException e) {
            return failure(e.getCause());
        } catch (InterruptedException e) {
            thread.interrupt();
            task.cancel(true);
            Thread.currentThread().interrupt();
            return failure(e);
        } catch (CancellationException e) {
            return failure(e);
        }
    }

    /**
     * Determines if the current instance represents a successful state.
     *
     * @return true if the current instance is of type Success, false otherwise
     */
    default boolean isSuccess() {
        return this instanceof Success<?>;
    }

    /**
     * Determines if the current instance represents a failure state.
     *
     * @return {@code true} if the current instance is of type {@code Failure}, otherwise {@code false}.
     */
    default boolean isFailure() {
        return this instanceof Failure<?>;
    }

    /**
     * Retrieves the value encapsulated in this instance if it represents a success.
     * Throws a NoSuchElementException if this instance represents a failure.
     *
     * @return the value of this instance if it is a success
     * @throws NoSuchElementException if this instance is a failure
     */
    default Value get() {
        return switch (this) {
            case Success<Value> s -> s.value();
            case Failure<Value> f -> throw new NoSuchElementException(
                "No value present. Try is a Failure.", f.cause()
            );
        };
    }

    /**
     * Retrieves the cause of failure if the instance represents a failed state.
     * For a successful state, this method throws a NoSuchElementException.
     *
     * @return the throwable cause of the failure if the instance is a Failure
     * @throws NoSuchElementException if the instance is a Success as there is no cause
     */
    default Throwable getCause() {
        return switch (this) {
            case Failure<Value> f -> f.cause();
            case Success<Value> _ -> throw new NoSuchElementException(
                "No cause present. Try is a Success."
            );
        };
    }

    /**
     * Transforms the value held by this instance using the provided mapping function.
     * If this instance represents a successful result, the mapping function is applied
     * to its value. If this instance represents a failure, the failure is propagated.
     *
     * @param <NewValue> the type of the resulting value after applying the mapping function
     * @param mapper     the function to apply to the value if this instance represents a success
     * @return a new instance of {@code Try} containing the mapped value if successful,
     * or the original failure if unsuccessful
     */
    default <NewValue> Try<NewValue> map(Function<? super Value, ? extends NewValue> mapper) {
        return switch (this) {
            case Success<Value> s -> {
                try {
                    yield success(mapper.apply(s.value()));
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
            case Failure<Value> f -> failure(f.cause());
        };
    }

    /**
     * Applies the provided mapping function to the value contained within this `Try` instance
     * if it represents a successful outcome. The mapping function may produce a new `Try` instance
     * representing either success or failure. If this instance is already a failure, it
     * will return a failure with the same cause.
     *
     * @param <NewValue> the type of the result contained in the new `Try` instance
     * @param mapper     the mapping function to apply to the value, which produces a `Try` instance
     * @return a new `Try` instance produced by applying the mapping function to the value,
     * or a failure if either this instance is a failure or the function throws an exception
     */
    default <NewValue> Try<NewValue> flatMap(Function<? super Value, Try<NewValue>> mapper) {
        return switch (this) {
            case Success<Value> s -> {
                try {
                    yield mapper.apply(s.value());
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
            case Failure<Value> f -> failure(f.cause());
        };
    }

    /**
     * Applies the given mapping function to the cause of a failed {@code Try} instance
     * and returns the resulting {@code Try}. If the instance represents success, the value
     * is propagated unchanged.
     *
     * <p>This is the dual of {@link #flatMap}: it operates on the failure channel instead of
     * the value channel, allowing recovery from a known failure by running another fallible
     * computation. If the mapper itself throws or returns {@code null}, the exception is
     * captured and returned as a new {@code Failure}.
     *
     * @param mapper a function that maps the current cause to a new {@code Try}; must not be {@code null}
     * @return the mapped {@code Try} for {@code Failure}, or this instance unchanged for {@code Success}
     * @throws NullPointerException if {@code mapper} itself is {@code null}
     */
    default Try<Value> flatMapError(
        Function<? super Throwable, ? extends Try<? extends Value>> mapper
    ) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Success<Value> _ -> this;
            case Failure<Value> f -> {
                try {
                    Try<? extends Value> mapped = Objects.requireNonNull(
                        mapper.apply(f.cause()),
                        "mapper returned null"
                    );
                    yield mapped.fold(Try::success, Try::failure);
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
        };
    }

    /**
     * Executes {@code action} with the value if this is a {@link Success}, and returns this
     * instance unchanged. This is the name the other types use for the same operation; it does
     * the same as {@link #onSuccess(Consumer)}.
     *
     * <p>An exception thrown by {@code action} is not captured: it reaches the caller.
     *
     * @param action a consumer of the value; must not be {@code null}
     * @return this instance
     * @throws NullPointerException if {@code action} is {@code null}
     */
    default Try<Value> peek(Consumer<? super Value> action) {
        Objects.requireNonNull(action, "action");
        return onSuccess(action);
    }

    /**
     * Executes {@code action} with the cause if this is a {@link Failure}, and returns this
     * instance unchanged. This is the name the other types use for the same operation; it does
     * the same as {@link #onFailure(Consumer)}.
     *
     * <p>An exception thrown by {@code action} is not captured: it reaches the caller.
     *
     * @param action a consumer of the cause; must not be {@code null}
     * @return this instance
     * @throws NullPointerException if {@code action} is {@code null}
     */
    default Try<Value> peekError(Consumer<? super Throwable> action) {
        Objects.requireNonNull(action, "action");
        return onFailure(action);
    }

    /**
     * Performs the given action if the current instance represents a successful outcome.
     *
     * @param action a {@code Consumer} to be executed with the value of a successful outcome
     * @return the current {@code Try} instance
     */
    default Try<Value> onSuccess(Consumer<? super Value> action) {
        if (this instanceof Success<Value>(Value value)) {
            action.accept(value);
        }
        return this;
    }

    /**
     * Executes a specified action if this instance represents a failure.
     *
     * @param action the action to be executed, accepting the throwable cause of the failure
     * @return the current instance of {@code Try<Value>}
     */
    default Try<Value> onFailure(Consumer<? super Throwable> action) {
        if (this instanceof Failure<Value>(Throwable cause)) {
            action.accept(cause);
        }
        return this;
    }

    /**
     * Applies {@code onSuccess} to the value when this is a {@code Success}, or
     * {@code onFailure} to the cause when this is a {@code Failure}.
     *
     * <p>This is the void terminal counterpart to
     * {@link #fold(java.util.function.Function, java.util.function.Function) fold} — use it
     * when you need to perform side effects on both tracks without producing a return value.
     * It forces both branches to be handled explicitly.
     *
     * <p>Example:
     * <pre>{@code
     * Try.of(() -> readConfig(path))
     *    .match(
     *        config  -> applyConfig(config),
     *        failure -> log.error("config unavailable", failure)
     *    );
     * }</pre>
     *
     * @param onSuccess consumer called with the value when this is a {@code Success};
     *                  must not be {@code null}
     * @param onFailure consumer called with the cause when this is a {@code Failure};
     *                  must not be {@code null}
     * @throws NullPointerException if {@code onSuccess} or {@code onFailure} is {@code null}
     */
    default void match(
        Consumer<? super Value> onSuccess,
        Consumer<? super Throwable> onFailure
    ) {
        Objects.requireNonNull(onSuccess, "onSuccess");
        Objects.requireNonNull(onFailure, "onFailure");
        switch (this) {
            case Success<Value> s -> onSuccess.accept(s.value());
            case Failure<Value> f -> onFailure.accept(f.cause());
        }
    }

    /**
     * Recovers from a failure by applying a recovery function to the underlying throwable.
     * If the current instance represents a success, it is returned as is.
     * Otherwise, the recovery function is applied to the cause of the failure to produce a new success value.
     * If the recovery function itself throws an exception, the method returns a new failure wrapping the thrown exception.
     *
     * @param recoverFn the recovery function to apply in case of failure, accepting the throwable cause of the failure
     *                  and producing a new value
     * @return a {@code Try} instance representing either the original success, a new success generated by applying
     * the recovery function, or a new failure resulting from an exception thrown by the recovery function
     */
    default Try<Value> recover(Function<? super Throwable, ? extends Value> recoverFn) {
        Objects.requireNonNull(recoverFn, "recoverFn");
        return switch (this) {
            case Success<Value> s -> this;
            case Failure<Value> f -> {
                try {
                    yield success(recoverFn.apply(f.cause()));
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
        };
    }

    /**
     * Recovers from a failure by applying the given recovery function to the cause of the failure.
     *
     * @param recoverFn the function that takes a throwable and returns a new {@code Try} instance
     *                  for recovery. It is applied only in case of a failure.
     * @return the original success instance if this is a success, or the result of the recovery
     * function if this is a failure.
     */
    default Try<Value> recoverWith(Function<? super Throwable, Try<Value>> recoverFn) {
        Objects.requireNonNull(recoverFn, "recoverFn");
        return switch (this) {
            case Success<Value> _ -> this;
            case Failure<Value> f -> {
                try {
                    Try<Value> recovered = recoverFn.apply(f.cause());
                    yield Objects.requireNonNull(recovered, "recoverFn returned null");
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
        };
    }

    /**
     * Recovers from a failure if — and only if — the exception is an instance of
     * {@code exceptionType}, applying the recovery function to produce a new success value.
     *
     * <p>If this is a {@code Success}, or if the exception does not match
     * {@code exceptionType}, this instance is returned unchanged.
     * If the recovery function throws, the exception is captured as a new {@code Failure}.
     *
     * @param <X>           the exception type to match
     * @param exceptionType the class of the exception to recover from
     * @param recovery      function that maps the matched exception to a recovery value
     * @return a {@code Success} with the recovered value, or this instance if the exception
     *         did not match or if this is already a {@code Success}
     */
    default <X extends Throwable> Try<Value> recover(
        Class<X> exceptionType,
        Function<? super X, ? extends Value> recovery) {
        Objects.requireNonNull(exceptionType, "exceptionType");
        Objects.requireNonNull(recovery, "recovery");
        return switch (this) {
            case Success<Value> _ -> this;
            case Failure<Value> f -> {
                if (!exceptionType.isInstance(f.cause())) yield this;
                try {
                    yield success(Objects.requireNonNull(
                        recovery.apply(exceptionType.cast(f.cause())), "recovery returned null"));
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
        };
    }

    /**
     * Recovers from a failure if — and only if — the exception is an instance of
     * {@code exceptionType}, by applying the recovery function which returns a new
     * {@code Try<Value>} for chaining further fallible computations.
     *
     * <p>If this is a {@code Success}, or if the exception does not match
     * {@code exceptionType}, this instance is returned unchanged.
     * If the recovery function throws or returns {@code null}, the exception is captured
     * as a new {@code Failure}.
     *
     * @param <X>           the exception type to match
     * @param exceptionType the class of the exception to recover from
     * @param recovery      function that maps the matched exception to a new {@code Try}
     * @return the result of the recovery function, or this instance if the exception
     *         did not match or if this is already a {@code Success}
     */
    @SuppressWarnings("unchecked")
    default <X extends Throwable> Try<Value> recoverWith(
        Class<X> exceptionType,
        Function<? super X, ? extends Try<? extends Value>> recovery) {
        Objects.requireNonNull(exceptionType, "exceptionType");
        Objects.requireNonNull(recovery, "recovery");
        return switch (this) {
            case Success<Value> _ -> this;
            case Failure<Value> f -> {
                if (!exceptionType.isInstance(f.cause())) yield this;
                try {
                    yield (Try<Value>) Objects.requireNonNull(
                        recovery.apply(exceptionType.cast(f.cause())), "recovery returned null");
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
        };
    }

    /**
     * Rethrows the failure if it is fatal, otherwise returns this instance unchanged.
     *
     * <p>{@link #of(CheckedSupplier) Try.of} captures every {@code Throwable}, so fatal
     * conditions ({@link OutOfMemoryError}, {@link InterruptedException}, …) become
     * ordinary {@code Failure} values that {@code recover}/{@code recoverWith} will
     * happily swallow. Placing {@code rethrowFatal()} right after the capture makes a
     * border strict: fatal failures propagate, domain failures stay on the track.
     *
     * <pre>{@code
     * Try.of(() -> repository.fetch(id))
     *    .rethrowFatal()
     *    .toResult(StoreUnavailable::new);
     * }</pre>
     *
     * <p>Delegates to {@link NonFatal#rethrowIfFatal(Throwable)}, which inspects the
     * failure's cause chain and suppressed exceptions (where {@link Resource} parks a
     * release failure alongside the body's) — see that method for the exact rethrow
     * contract: Error priority, interrupt-flag propagation, wrapping rules, and the
     * traversal bound.
     *
     * <p><strong>Only effective at an outermost call site.</strong> The combinators
     * that re-capture what their lambdas throw — {@code map}, {@code flatMap},
     * {@code flatMapError}, {@code mapFailure}, {@code recover}, {@code recoverWith},
     * and the fallible {@code filter} overloads — also re-capture what
     * {@code rethrowFatal()} rethrows. Calling it <em>inside</em> one, e.g.
     * {@code loadA().flatMap(a -> Try.of(() -> fetchB(a)).rethrowFatal())}, silently
     * converts the rethrown fatal back into a {@code Failure}. Call it on the
     * pipeline's result instead, outside any lambda.
     *
     * @return this instance, if it is a {@code Success} or a non-fatal {@code Failure}
     * @throws Error               if a fatal {@code Error} is reachable from the failure
     * @throws CompletionException if an {@link InterruptedException} is reachable from
     *                             the failure and no fatal {@code Error} is present
     * @see NonFatal#rethrowIfFatal(Throwable)
     */
    default Try<Value> rethrowFatal() {
        if (this instanceof Failure<Value> f) {
            NonFatal.rethrowIfFatal(f.cause());
        }
        return this;
    }

    /**
     * Returns the value if this instance is a {@code Success}, or the specified fallback value if it is a {@code Failure}.
     *
     * @param fallback the value to return if this instance is a {@code Failure}.
     * @return the value of this instance if it is a {@code Success}, or the specified fallback value if it is a {@code Failure}.
     */
    default Value getOrElse(Value fallback) {
        return this instanceof Success<Value>(Value value) ? value : fallback;
    }

    /**
     * Returns the value of this {@code Try} if it is a {@code Success}, or retrieves a fallback
     * value using the provided {@code fallbackSupplier} if it is a {@code Failure}.
     *
     * @param fallbackSupplier a {@code Supplier} that provides an alternative value to return
     *                         if this {@code Try} is a {@code Failure}.
     * @return the value of this {@code Try} if it is a {@code Success}, or the value supplied
     * by {@code fallbackSupplier} if it is a {@code Failure}.
     */
    default Value getOrElseGet(Supplier<? extends Value> fallbackSupplier) {
        Objects.requireNonNull(fallbackSupplier, "fallbackSupplier");
        return this instanceof Success<Value>(Value value) ? value : fallbackSupplier.get();
    }

    /**
     * Returns the value of this {@code Try} if it is a {@code Success}, or {@code null} if it is a {@code Failure}.
     *
     * @return the successful value if this {@code Try} is a {@code Success}, or {@code null} if it is a {@code Failure}.
     */
    default @Nullable Value getOrNull() {
        return this instanceof Success<Value>(Value value) ? value : null;
    }

    /**
     * Returns the successful value if this instance is a {@code Success}, or throws an exception
     * if this instance is a {@code Failure}.
     *
     * @return the successful value of this {@code Try} if it is a {@code Success}.
     * @throws Exception        if this {@code Try} is a {@code Failure} and the failure cause is an {@code Exception}.
     * @throws Error            if this {@code Try} is a {@code Failure} and the failure cause is an {@code Error}.
     * @throws RuntimeException if this {@code Try} is a {@code Failure} and the failure cause is neither an
     *                          {@code Exception} nor an {@code Error} (a bare {@code Throwable}).
     */
    default Value getOrThrow() throws Exception {
        return switch (this) {
            case Success<Value> s -> s.value();
            case Failure<Value> f -> {
                Throwable cause = f.cause();
                if (cause instanceof Exception exception) {
                    throw exception;
                }
                if (cause instanceof Error error) {
                    throw error;
                }
                throw new RuntimeException(cause);
            }
        };
    }

    /**
     * Returns the value if this instance is a Success, or throws the exception
     * provided by the exceptionMapper if this instance is a Failure.
     *
     * @param exceptionMapper a function to map the failure cause (Throwable)
     *                        to a RuntimeException that will be thrown.
     * @return the value if this is a Success.
     * @throws RuntimeException if this is a Failure and the exceptionMapper is invoked.
     */
    default Value getOrThrow(Function<? super Throwable, ? extends RuntimeException> exceptionMapper) {
        return switch (this) {
            case Success<Value> s -> s.value();
            case Failure<Value> f -> throw exceptionMapper.apply(f.cause());
        };
    }

    /**
     * Folds the current {@code Try} instance into a single value by applying one of two provided functions.
     * If this {@code Try} is a {@code Success}, the {@code onSuccess} function is applied to the value.
     * If this {@code Try} is a {@code Failure}, the {@code onFailure} function is applied to the cause.
     *
     * @param <Folded>  the type of the result after applying one of the functions
     * @param onSuccess a function to apply to the value if this {@code Try} is a {@code Success}
     * @param onFailure a function to apply to the cause if this {@code Try} is a {@code Failure}
     * @return the result of applying the appropriate function based on the state of this {@code Try}
     */
    default <Folded> Folded fold(
        Function<? super Value, ? extends Folded> onSuccess,
        Function<? super Throwable, ? extends Folded> onFailure
    ) {
        return switch (this) {
            case Success<Value> s -> onSuccess.apply(s.value());
            case Failure<Value> f -> onFailure.apply(f.cause());
        };
    }

    /**
     * Filters the Try based on the given predicate.
     * If this is a Success and the predicate evaluates to true, the result is this Try instance.
     * If the predicate evaluates to false, a Failure is returned using an {@link IllegalArgumentException}.
     * If this is already a Failure, the result remains unchanged.
     *
     * <p>{@code predicate} is validated eagerly with {@link Objects#requireNonNull} before any
     * value is tested (via delegation to {@link #filter(Predicate, Supplier)}).
     * See also {@link #filter(Predicate, Supplier)} and {@link #filter(Predicate, java.util.function.Function)}.
     *
     * @param predicate the condition to evaluate for the value if this is a Success; must not be {@code null}
     * @return a Success if the predicate evaluates to true, or a Failure otherwise
     * @throws NullPointerException if {@code predicate} is {@code null}
     */
    default Try<Value> filter(Predicate<? super Value> predicate) {
        return filter(predicate, () -> new IllegalArgumentException("Predicate does not hold for value"));
    }

    /**
     * Filters the Try based on the given predicate.
     * If this is a Success and the predicate evaluates to true, the result is this Try instance.
     * If the predicate evaluates to false, a Failure is returned using the provided throwable supplier.
     * If this is already a Failure, the result remains unchanged.
     *
     * <p>Both {@code predicate} and {@code throwableSupplier} are validated eagerly with
     * {@link Objects#requireNonNull} before any value is tested, regardless of whether this
     * instance is a {@code Success} or {@code Failure}.
     * {@code throwableSupplier} is only invoked when the predicate evaluates to {@code false}.
     * See also {@link #filter(Predicate)} and {@link #filter(Predicate, java.util.function.Function)}.
     *
     * @param predicate         the condition to evaluate for the value if this is a Success; must not be {@code null}
     * @param throwableSupplier a supplier to provide the throwable for the Failure if the predicate evaluates to false;
     *                          must not be {@code null}
     * @return a Success if the predicate evaluates to true, or a Failure otherwise
     * @throws NullPointerException if {@code predicate} or {@code throwableSupplier} is {@code null}
     */
    default Try<Value> filter(Predicate<? super Value> predicate, Supplier<? extends Throwable> throwableSupplier) {
        Objects.requireNonNull(predicate, "predicate");
        Objects.requireNonNull(throwableSupplier, "throwableSupplier");
        return switch (this) {
            case Success<Value> s -> {
                try {
                    yield predicate.test(s.value()) ? this : failure(throwableSupplier.get());
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
            case Failure<Value> _ -> this;
        };
    }

    /**
     * Filters this {@code Try} using a predicate and a contextual error function that receives
     * the value that failed the test. If this is a {@code Failure}, it is returned unchanged.
     * If this is a {@code Success} and the predicate returns {@code false}, a {@code Failure}
     * is returned with the throwable produced by {@code errorFn} applied to the value.
     *
     * <p>Unlike {@link #filter(Predicate, Supplier)}, the error function can produce a message
     * that includes the offending value:
     * <pre>{@code
     * Try.of(() -> parseAge(input))
     *    .filter(age -> age >= 0, age -> new IllegalArgumentException("negative age: " + age));
     * }</pre>
     *
     * <p>On the Success path, if {@code predicate} throws, the exception is captured and returned
     * as a {@code Failure}; if {@code errorFn} returns {@code null}, a
     * {@code Failure(NullPointerException)} is returned rather than propagating the NPE.
     * {@code errorFn} is only invoked when the predicate evaluates to {@code false}.
     * Note that a {@code null} {@code predicate} or {@code errorFn} is detected eagerly
     * and <em>does</em> throw {@code NullPointerException} before any value is tested, regardless
     * of whether this instance is a {@code Success} or {@code Failure}.
     * See also {@link #filter(Predicate)} and {@link #filter(Predicate, Supplier)}.
     *
     * @param predicate the condition to test the value; must not be {@code null}
     * @param errorFn   a function that produces the throwable when the predicate fails;
     *                  must not be {@code null}; if it returns {@code null}, a
     *                  {@code Failure(NullPointerException)} is returned
     * @return this instance if the predicate holds or this is already a {@code Failure};
     *         otherwise a new {@code Failure} produced by {@code errorFn}
     * @throws NullPointerException if {@code predicate} or {@code errorFn} is {@code null}
     */
    default Try<Value> filter(Predicate<? super Value> predicate, Function<? super Value, ? extends Throwable> errorFn) {
        Objects.requireNonNull(predicate, "predicate");
        Objects.requireNonNull(errorFn, "errorFn");
        return switch (this) {
            case Success<Value> s -> {
                try {
                    if (predicate.test(s.value())) {
                        yield this;
                    }
                    yield failure(Objects.requireNonNull(errorFn.apply(s.value()), "errorFn returned null"));
                } catch (Throwable t) {
                    yield failure(t);
                }
            }
            case Failure<Value> _ -> this;
        };
    }

    /**
     * Converts the current {@code Try} instance into a {@code Result} representation.
     * If this {@code Try} is a {@code Success}, the resulting {@code Result} will be "ok"
     * with the successful value. If this {@code Try} is a {@code Failure}, the resulting
     * {@code Result} will be "err" with the failure cause.
     *
     * @return a {@code Result} instance where the success value is mapped to "ok"
     * and the failure cause is mapped to "err".
     */
    default Result<Value, Throwable> toResult() {
        return switch (this) {
            case Success<Value> s -> Result.ok(s.value());
            case Failure<Value> f -> Result.err(f.cause());
        };
    }

    /**
     * Converts this {@code Try} into a {@code Result<Value, E>} using a custom error mapper.
     * If this is a {@code Success}, returns {@code Ok} with the same value.
     * If this is a {@code Failure}, applies {@code errorMapper} to the cause and returns {@code Err}.
     *
     * <p>This overload is preferred over {@link #toResult()} when a typed error is needed:
     * <pre>{@code
     * Result<Config, String> r = Try.of(this::loadConfig)
     *     .toResult(e -> "load failed: " + e.getMessage());
     * }</pre>
     *
     * <p><strong>A throwing {@code errorMapper} propagates.</strong> {@code toResult} is an exit
     * point, not a pipeline stage: unlike {@link #map}, {@link #mapFailure} and the
     * {@code recover} family, it does not capture what its function throws. If
     * {@code errorMapper} throws, the exception or error reaches the caller as-is and no
     * {@code Result} is produced. This makes the mapper a valid place to let fatal conditions
     * escape while mapping everything else to a domain error:
     * <pre>{@code
     * Result<Config, ConfigError> r = Try.of(this::loadConfig)
     *     .toResult(e -> {
     *         NonFatal.rethrowIfFatal(e);
     *         return ConfigError.unreadable(e);
     *     });
     * }</pre>
     * {@link #rethrowFatal()} placed before {@code toResult} achieves the same without a
     * block lambda. On {@code Success} the mapper is not invoked.
     *
     * @param <E>         the error type of the resulting {@code Result}
     * @param errorMapper a function that maps the failure cause to the error value; must not return {@code null};
     *                    anything it throws propagates to the caller
     * @return {@code Ok(value)} on success, or {@code Err(errorMapper.apply(cause))} on failure
     * @throws NullPointerException if {@code errorMapper} is {@code null} or returns {@code null}
     * @see NonFatal#rethrowIfFatal(Throwable)
     */
    default <E> Result<Value, E> toResult(Function<? super Throwable, ? extends E> errorMapper) {
        Objects.requireNonNull(errorMapper, "errorMapper");
        return switch (this) {
            case Success<Value> s -> Result.ok(s.value());
            case Failure<Value> f -> Result.err(
                Objects.requireNonNull(errorMapper.apply(f.cause()), "errorMapper returned null")
            );
        };
    }

    /**
     * Converts a {@link Result} into a {@link Try} instance.
     * If the {@code Result} is successful (contains a value), a successful {@code Try} is returned.
     * If the {@code Result} contains an error, a failed {@code Try} is returned with the corresponding cause.
     *
     * <p>The value type parameter is covariant ({@code Result<? extends V, ...>}), so a
     * {@code Result<String, IOException>} is accepted where {@code Try<CharSequence>} is expected.
     *
     * @param <V>    the type of the successful value
     * @param result the {@code Result} to convert into a {@code Try}; must not be {@code null}
     * @return a {@code Try} representing either the successful value or the failure cause contained in the {@code Result}
     * @throws NullPointerException if {@code result} is {@code null}
     */
    @SuppressWarnings("unchecked")
    static <V> Try<V> fromResult(Result<? extends V, ? extends Throwable> result) {
        Objects.requireNonNull(result, "result");
        return switch (result) {
            case Result.Ok<?, ?>  ok  -> Try.success((V) ok.value());
            case Result.Err<?, ?> err -> Try.failure((Throwable) err.error());
        };
    }


    /**
     * Transforms the failure cause using the given function, leaving a {@code Success} unchanged.
     * If this is a {@code Failure} and {@code mapper} itself throws, the thrown exception becomes
     * the new cause (mirroring the behaviour of {@link #map} on the success channel).
     *
     * <p>Useful for wrapping low-level exceptions into domain exceptions:
     * <pre>{@code
     * Try.of(db::query)
     *    .mapFailure(e -> new RepositoryException("query failed", e));
     * }</pre>
     *
     * @param mapper a function that maps the current cause to a new {@link Throwable}; must not return {@code null}
     * @return this instance if {@code Success}, or a new {@code Failure} with the mapped cause;
     *         if {@code mapper} returns {@code null} or throws, the exception is wrapped as a new {@code Failure}
     * @throws NullPointerException if {@code mapper} itself is {@code null}
     */
    default Try<Value> mapFailure(Function<? super Throwable, ? extends Throwable> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Success<Value> _ -> this;
            case Failure<Value> f -> {
                try {
                    yield Try.failure(
                        Objects.requireNonNull(mapper.apply(f.cause()), "mapper returned null")
                    );
                } catch (Throwable t) {
                    yield Try.failure(t);
                }
            }
        };
    }

    /**
     * Returns a single-element {@link Stream} containing the success value, or an empty stream on failure.
     * Mirrors {@link Option#stream()} for consistency.
     *
     * <ul>
     *   <li>{@code Success(v) → Stream.of(v)}</li>
     *   <li>{@code Failure    → Stream.empty()}</li>
     * </ul>
     *
     * @return a stream containing the value if this is a {@code Success}, or an empty stream otherwise
     */
    default Stream<Value> stream() {
        return switch (this) {
            case Success<Value> s -> Stream.of(s.value());
            case Failure<Value> _ -> Stream.empty();
        };
    }

    // ---------- Interoperability: Try <-> Option / Result ----------

    /**
     * Converts the current instance to an Option.
     * If the instance is a Success, wraps its value in an Option.
     * If the instance is a Failure, returns an empty Option.
     *
     * @return an Option containing the value if the instance is a Success,
     * or an empty Option if the instance is a Failure.
     */
    default Option<Value> toOption() {
        return switch (this) {
            case Success<Value> s -> Option.ofNullable(s.value()); // null => None
            case Failure<Value> _ -> Option.none();
        };
    }

    /**
     * Converts this {@code Try} to an {@link Either}.
     *
     * <p>{@code Success(v)} maps to {@link Either#right(Object)}; {@code Failure(t)} maps to
     * {@link Either#left(Object)}. This reflects the natural equivalence between
     * {@code Try<V>} and {@code Either<Throwable, V>}.
     *
     * <p><strong>Note:</strong> unlike {@link #toOption()}, this method does not tolerate a
     * {@code null} success value, because {@link Either} enforces non-null values on both
     * tracks. If this {@code Try} is a {@code Success} wrapping {@code null} (e.g. a
     * {@code Try<Void>}), a {@link NullPointerException} will be thrown.
     *
     * @return an {@code Either<Throwable, Value>} equivalent of this {@code Try}
     * @throws NullPointerException if this is a {@code Success} whose value is {@code null}
     */
    default Either<Throwable, Value> toEither() {
        return switch (this) {
            case Success<Value> s -> Either.right(
                Objects.requireNonNull(s.value(), "Cannot convert Success(null) to Either; Either does not allow null values")
            );
            case Failure<Value> f -> Either.left(f.cause());
        };
    }

    /**
     * Converts this {@code Try} into an already-completed {@link CompletableFuture}.
     *
     * <p>If this is a {@code Success}, returns a future completed normally with the value.
     * If this is a {@code Failure}, returns a future completed exceptionally with the cause.
     *
     * @return a completed {@code CompletableFuture<Value>}
     */
    default CompletableFuture<Value> toFuture() {
        return switch (this) {
            case Success<Value> s -> CompletableFuture.completedFuture(s.value());
            case Failure<Value> f -> CompletableFuture.failedFuture(f.cause());
        };
    }

    /**
     * Converts an {@link Option} to a {@link Try}. If the {@link Option} contains a value, a successful {@link Try}
     * is returned with that value. Otherwise, a failed {@link Try} is created using the supplied exception.
     *
     * @param <V>               the type of the value contained in the {@link Option}.
     * @param opt               the {@link Option} to be converted into a {@link Try}, must not be null.
     * @param exceptionSupplier the supplier of the exception to be used when the {@link Option} is empty, must not be null.
     * @return a {@link Try} representing either a success containing the value of the {@link Option},
     * or a failure containing the exception provided by the supplier.
     */
    static <V> Try<V> fromOption(Option<? extends V> opt, Supplier<? extends Throwable> exceptionSupplier) {
        Objects.requireNonNull(opt, "opt");
        Objects.requireNonNull(exceptionSupplier, "exceptionSupplier");
        return switch (opt) {
            case Option.Some<? extends V> s -> Try.success(s.value());
            case Option.None<? extends V> _ -> Try.failure(
                Objects.requireNonNull(exceptionSupplier.get(), "exceptionSupplier returned null")
            );
        };
    }

    /**
     * Converts a {@link Optional} into a {@link Try}.
     * If the {@code Optional} contains a value, returns {@code Success} with that value.
     * If the {@code Optional} is empty, returns {@code Failure} with the exception
     * provided by {@code exceptionSupplier}.
     *
     * @param <V>               the value type
     * @param optional          the {@code Optional} to convert; must not be {@code null}
     * @param exceptionSupplier a supplier for the throwable to use when the {@code Optional} is empty;
     *                          must not be {@code null} and must not return {@code null}
     * @return {@code Success(value)} if the {@code Optional} is present,
     *         or {@code Failure(exception)} if empty
     * @throws NullPointerException if {@code optional} or {@code exceptionSupplier} is {@code null}
     */
    static <V> Try<V> fromOptional(Optional<? extends V> optional, Supplier<? extends Throwable> exceptionSupplier) {
        Objects.requireNonNull(optional, "optional");
        Objects.requireNonNull(exceptionSupplier, "exceptionSupplier");
        return optional.isPresent()
            ? Try.success(optional.get())
            : Try.failure(Objects.requireNonNull(exceptionSupplier.get(), "exceptionSupplier returned null"));
    }

    // ---------- CompletableFuture interop ----------

    /**
     * Converts a {@link CompletableFuture} into a {@code Try} by blocking until the future
     * completes.
     *
     * <p>If the future completes normally, returns {@code Success(value)}.
     * If the future completes exceptionally, the {@link CompletionException} wrapper is
     * unwrapped and the original cause is stored as {@code Failure(cause)}.
     * If the future was cancelled, returns {@code Failure(CancellationException)}.
     *
     * @param <V>    the type of the future's value
     * @param future the {@code CompletableFuture} to convert; must not be {@code null}
     * @return {@code Success(value)} on normal completion, or {@code Failure(cause)} otherwise
     * @throws NullPointerException if {@code future} is {@code null}
     */
    static <V> Try<V> fromFuture(CompletableFuture<? extends V> future) {
        Objects.requireNonNull(future, "future must not be null");
        try {
            return Try.success(future.join());
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            return Try.failure(cause != null ? cause : e);
        } catch (CancellationException e) {
            return Try.failure(e);
        }
    }

    /**
     * Converts an {@link Either} into a {@code Try}.
     *
     * <p>{@code Either.right(v)} maps to {@code Try.success(v)};
     * {@code Either.left(l)} maps to {@code Try.failure(leftMapper.apply(l))}.
     *
     * <p>This is the inverse of {@link #toEither()}, completing the bidirectional bridge
     * between {@code Try} and {@code Either}.
     *
     * <p>Example:
     * <pre>{@code
     * Either<String, Integer> right = Either.right(42);
     * Try<Integer> t1 = Try.fromEither(right, IllegalArgumentException::new);
     * // Try.success(42)
     *
     * Either<String, Integer> left = Either.left("not found");
     * Try<Integer> t2 = Try.fromEither(left, IllegalArgumentException::new);
     * // Try.failure(new IllegalArgumentException("not found"))
     * }</pre>
     *
     * <p>Both type parameters are covariant ({@code Either<? extends L, ? extends R>}), so a
     * {@code Either<String, Integer>} is accepted where {@code Try<Number>} is expected.
     *
     * @param <L>        the left (error) type of the {@code Either}
     * @param <R>        the right (success) type of the {@code Either}
     * @param either     the {@code Either} to convert; must not be {@code null}
     * @param leftMapper a function that maps the left value to a {@link Throwable};
     *                   must not be {@code null} and must not return {@code null}
     * @return {@code Try.success(right)} if the {@code Either} is right, or
     *         {@code Try.failure(leftMapper.apply(left))} if it is left
     * @throws NullPointerException if {@code either} or {@code leftMapper} is {@code null},
     *                              or if {@code leftMapper} returns {@code null}
     */
    @SuppressWarnings("unchecked")
    static <L, R> Try<R> fromEither(Either<? extends L, ? extends R> either, Function<? super L, ? extends Throwable> leftMapper) {
        Objects.requireNonNull(either, "either");
        Objects.requireNonNull(leftMapper, "leftMapper");
        return switch (either) {
            case Either.Right<?, ?> right -> Try.success((R) right.value());
            case Either.Left<?, ?>  left  -> Try.failure(
                Objects.requireNonNull(leftMapper.apply((L) left.value()), "leftMapper returned null")
            );
        };
    }

    /**
     * Converts this {@code Try} to a standard {@link Optional Optional&lt;V&gt;}.
     *
     * <p>{@code Success(v)} maps to {@code Optional.ofNullable(v)}; {@code Failure} maps to
     * {@link Optional#empty()}. This is the inverse of
     * {@link #fromOptional(Optional, Supplier) fromOptional}, completing the bidirectional bridge
     * between {@code Try} and {@code Optional}.
     *
     * <p><strong>Note:</strong> error details are discarded on failure. Use {@link #toResult()}
     * or {@link #toEither()} to preserve the exception in the converted value.
     *
     * <p>Example:
     * <pre>{@code
     * Try.success("hello").toOptional(); // Optional.of("hello")
     * Try.failure(ex).toOptional();      // Optional.empty()
     * Try.success(null).toOptional();    // Optional.empty()  — null success treated as absent
     * }</pre>
     *
     * @return {@code Optional.of(value)} if this is a non-null {@code Success}, or
     *         {@code Optional.empty()} if this is a {@code Failure} or a {@code Success(null)}
     */
    default Optional<Value> toOptional() {
        return switch (this) {
            case Success<Value> s -> Optional.ofNullable(s.value());
            case Failure<Value> _ -> Optional.empty();
        };
    }

    // ---------- Collectors ----------

    /**
     * A typed container holding the two partitions produced by {@link #partitioningBy()}.
     *
     * <p>The {@code successes} list uses {@link Collections#unmodifiableList} over a new
     * {@link ArrayList} (not {@link java.util.List#copyOf}) so that {@code null} values
     * produced by {@link #run(CheckedRunnable) Try.run(...)} are preserved. The same
     * strategy applies in {@link #sequence(Iterable)}, {@link #traverse(Iterable, java.util.function.Function)},
     * and {@link #toList()}. The rationale is documented in
     * <a href="https://domix.github.io/dmx-fun/adr/adr-009-unmodifiable-list-try/">
     * ADR-009 — unmodifiableList instead of List.copyOf in Try</a>.
     *
     * @param <V>       the value type of the {@code Success} elements
     * @param successes an unmodifiable list of values from {@code Success} elements, in encounter order
     * @param failures  an unmodifiable list of causes from {@code Failure} elements, in encounter order
     */
    record Partition<V>(List<V> successes, List<Throwable> failures) {
        /**
         * Defensively copies both lists and null-checks them.
         * Uses {@link Collections#unmodifiableList} over a new {@link ArrayList} rather than
         * {@link List#copyOf} so that {@code null} success values produced by
         * {@link Try#run(CheckedRunnable) Try.run(...)} are preserved.
         */
        public Partition {
            Objects.requireNonNull(successes, "successes");
            Objects.requireNonNull(failures, "failures");
            successes = Collections.unmodifiableList(new ArrayList<>(successes));
            failures  = Collections.unmodifiableList(new ArrayList<>(failures));
        }
    }

    /**
     * Returns a {@link Collector} that accumulates a {@code Stream<Try<V>>} into a single
     * {@code Try<List<V>>}, failing on the first {@code Failure} encountered.
     *
     * <p><strong>Note:</strong> this Collector is <em>not</em> fail-fast. All stream elements
     * are always consumed. The accumulator records the first {@code Failure} cause and skips
     * subsequent values; the finisher returns that failure, or {@code Success(List)} if all
     * elements succeeded. Use {@link #sequence(Stream)} for true short-circuit behaviour.
     * The intentional difference between this collector and {@code sequence} is documented in
     * <a href="https://domix.github.io/dmx-fun/adr/adr-016-tolist-vs-sequence-consumption/">
     * ADR-016 — Try.toList() collector consumes the entire stream while sequence is fail-fast</a>.
     *
     * <p>Example:
     * <pre>{@code
     * Try<List<String>> result = ids.stream()
     *     .map(id -> Try.of(() -> load(id)))
     *     .collect(Try.toList());
     * }</pre>
     *
     * @param <V> the success value type
     * @return a collector producing {@code Try<List<V>>}
     */
    static <V> Collector<Try<V>, ?, Try<List<V>>> toList() {
        class Acc {
            final ArrayList<V> values = new ArrayList<>();
            Throwable firstFailure = null;
        }
        return Collector.of(
            Acc::new,
            (acc, t) -> {
                if (acc.firstFailure != null) return;
                if (t == null) throw new NullPointerException("toList stream contains a null element");
                if (t instanceof Failure<V> f) { acc.firstFailure = f.cause(); return; }
                acc.values.add(((Success<V>) t).value());
            },
            (a, b) -> {
                if (a.firstFailure != null) return a;
                if (b.firstFailure != null) { a.firstFailure = b.firstFailure; return a; }
                a.values.addAll(b.values);
                return a;
            },
            acc -> acc.firstFailure != null
                ? Try.failure(acc.firstFailure)
                : Try.success(Collections.unmodifiableList(acc.values))
        );
    }

    /**
     * Returns a {@link Collector} that partitions a {@code Stream<Try<V>>} into two typed
     * lists: {@link Partition#successes()} for values from {@code Success} elements, and
     * {@link Partition#failures()} for causes from {@code Failure} elements. Both lists are
     * unmodifiable and in encounter order.
     *
     * <p>Example:
     * <pre>{@code
     * Try.Partition<String> p = stream.collect(Try.partitioningBy());
     * p.successes(); // List<String>
     * p.failures();  // List<Throwable>
     * }</pre>
     *
     * @param <V> the success value type
     * @return a collector producing a {@link Partition} of successes and failures
     */
    static <V> Collector<Try<V>, ?, Partition<V>> partitioningBy() {
        class Acc {
            final ArrayList<V>         successes = new ArrayList<>();
            final ArrayList<Throwable> failures  = new ArrayList<>();
        }
        return Collector.of(
            Acc::new,
            (acc, t) -> {
                if (t == null) throw new NullPointerException("partitioningBy stream contains a null element");
                if (t instanceof Success<V> s) acc.successes.add(s.value());
                else acc.failures.add(((Failure<V>) t).cause());
            },
            (a, b) -> { a.successes.addAll(b.successes); a.failures.addAll(b.failures); return a; },
            acc -> new Partition<>(acc.successes, acc.failures)
        );
    }

    // ---------- sequence / traverse ----------

    /**
     * Transforms an iterable of {@code Try<V>} into a single {@code Try<List<V>>}.
     * If any element is a {@code Failure}, that failure is returned immediately (fail-fast).
     * If all elements are {@code Success}, returns {@code Success} containing an unmodifiable
     * list of values in encounter order.
     *
     * @param <V>   the value type
     * @param tries the iterable of Try values; must not be {@code null} and must not contain {@code null} elements
     * @return {@code Success(List<V>)} if all elements succeed, or the first {@code Failure} encountered
     * @throws NullPointerException if {@code tries} is {@code null} or contains a {@code null} element
     */
    static <V> Try<List<V>> sequence(Iterable<Try<V>> tries) {
        Objects.requireNonNull(tries, "tries");
        return sequence(StreamSupport.stream(tries.spliterator(), false));
    }

    /**
     * Transforms a stream of {@code Try<V>} into a single {@code Try<List<V>>}.
     * If any element is a {@code Failure}, that failure is returned immediately (fail-fast) and
     * the stream is closed. If all elements are {@code Success}, returns {@code Success} containing
     * an unmodifiable list of values in encounter order.
     *
     * <p>This operation is fail-fast: it uses a {@link java.util.stream.Gatherer} (finalized in
     * Java 24, JEP 485) that returns {@code false} from the integrator on the first {@code Failure},
     * causing the pipeline to stop consuming elements immediately. This contrasts with
     * {@link #toList()}, which always consumes the entire stream. The difference is documented in
     * <a href="https://domix.github.io/dmx-fun/adr/adr-016-tolist-vs-sequence-consumption/">
     * ADR-016 — Try.toList() collector consumes the entire stream while sequence is fail-fast</a>.
     *
     * @param <V>   the value type
     * @param tries the stream of Try values; must not be {@code null} and must not contain {@code null} elements
     * @return {@code Success(List<V>)} if all elements succeed, or the first {@code Failure} encountered
     * @throws NullPointerException if {@code tries} is {@code null} or contains a {@code null} element
     */
    static <V> Try<List<V>> sequence(Stream<Try<V>> tries) {
        Objects.requireNonNull(tries, "tries");
        try (var gathered = tries.gather(Gatherer.<Try<V>, ArrayList<V>, Try<List<V>>>ofSequential(
                ArrayList::new,
                (state, element, downstream) -> {
                    Objects.requireNonNull(element, "tries contains a null element");
                    if (element instanceof Failure<V> f) {
                        downstream.push(Try.failure(f.cause()));
                        return false;
                    }
                    state.add(((Success<V>) element).value());
                    return true;
                },
                (state, downstream) -> downstream.push(Try.success(Collections.unmodifiableList(state)))
        ))) {
            return gathered.findFirst().orElseThrow();
        }
    }

    /**
     * Maps each element of an iterable through {@code mapper} and collects the results into a
     * {@code Try<List<B>>}. Fails fast on the first {@code Failure} returned by the mapper.
     *
     * @param <A>    the input element type
     * @param <B>    the mapped value type
     * @param values the iterable of input values; must not be {@code null}
     * @param mapper a function that maps each value to a {@code Try}; must not be {@code null}
     *               and must not return {@code null}
     * @return {@code Success(List<B>)} if all mappings succeed, or the first {@code Failure} produced by the mapper
     * @throws NullPointerException if {@code values} or {@code mapper} is {@code null},
     *                              or if the mapper returns {@code null}
     */
    static <A, B> Try<List<B>> traverse(Iterable<A> values, Function<? super A, Try<B>> mapper) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        return traverse(StreamSupport.stream(values.spliterator(), false), mapper);
    }

    /**
     * Maps each element of a stream through {@code mapper} and collects the results into a
     * {@code Try<List<B>>}. Fails fast on the first {@code Failure} returned by the mapper;
     * the stream is closed in all cases.
     *
     * @param <A>    the input element type
     * @param <B>    the mapped value type
     * @param values the stream of input values; must not be {@code null}
     * @param mapper a function that maps each value to a {@code Try}; must not be {@code null}
     *               and must not return {@code null}
     * @return {@code Success(List<B>)} if all mappings succeed, or the first {@code Failure} produced by the mapper
     * @throws NullPointerException if {@code values} or {@code mapper} is {@code null},
     *                              or if the mapper returns {@code null}
     */
    static <A, B> Try<List<B>> traverse(Stream<A> values, Function<? super A, Try<B>> mapper) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        try (var gathered = values.gather(Gatherer.<A, ArrayList<B>, Try<List<B>>>ofSequential(
                ArrayList::new,
                (state, element, downstream) -> {
                    Try<B> t = Objects.requireNonNull(mapper.apply(element), "traverse mapper must not return null");
                    if (t instanceof Failure<B> f) {
                        downstream.push(Try.failure(f.cause()));
                        return false;
                    }
                    state.add(((Success<B>) t).value());
                    return true;
                },
                (state, downstream) -> downstream.push(Try.success(Collections.unmodifiableList(state)))
        ))) {
            return gathered.findFirst().orElseThrow();
        }
    }

    // ---------- zip / zip3 ----------

    /**
     * Combines two {@code Try} values into a single {@code Try} containing a {@link Tuple2}.
     * Fail-fast: returns the first {@code Failure} encountered.
     *
     * @param <V1> value type of the first try
     * @param <V2> value type of the second try
     * @param t1   first try; must not be {@code null}
     * @param t2   second try; must not be {@code null}
     * @return {@code Success(Tuple2(v1, v2))} if both succeed, otherwise the first {@code Failure}
     * @throws NullPointerException if {@code t1} or {@code t2} is {@code null}
     */
    static <V1, V2> Try<Tuple2<V1, V2>> zip(Try<? extends V1> t1, Try<? extends V2> t2) {
        Objects.requireNonNull(t1, "t1");
        Objects.requireNonNull(t2, "t2");
        if (t1 instanceof Failure<?> f) return Try.failure(f.cause());
        if (t2 instanceof Failure<?> f) return Try.failure(f.cause());
        V1 v1 = ((Success<? extends V1>) t1).value();
        V2 v2 = ((Success<? extends V2>) t2).value();
        return Try.success(new Tuple2<>(v1, v2));
    }

    /**
     * Combines three {@code Try} values into a single {@code Try} containing a {@link Tuple3}.
     * Fail-fast: returns the first {@code Failure} encountered.
     *
     * @param <V1> value type of the first try
     * @param <V2> value type of the second try
     * @param <V3> value type of the third try
     * @param t1   first try; must not be {@code null}
     * @param t2   second try; must not be {@code null}
     * @param t3   third try; must not be {@code null}
     * @return {@code Success(Tuple3(v1, v2, v3))} if all three succeed, otherwise the first {@code Failure}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3> Try<Tuple3<V1, V2, V3>> zip3(
            Try<? extends V1> t1,
            Try<? extends V2> t2,
            Try<? extends V3> t3) {
        Objects.requireNonNull(t1, "t1");
        Objects.requireNonNull(t2, "t2");
        Objects.requireNonNull(t3, "t3");
        if (t1 instanceof Failure<?> f) return Try.failure(f.cause());
        if (t2 instanceof Failure<?> f) return Try.failure(f.cause());
        if (t3 instanceof Failure<?> f) return Try.failure(f.cause());
        V1 v1 = ((Success<? extends V1>) t1).value();
        V2 v2 = ((Success<? extends V2>) t2).value();
        V3 v3 = ((Success<? extends V3>) t3).value();
        return Try.success(new Tuple3<>(v1, v2, v3));
    }

    /**
     * Combines three {@code Try} values using a {@link TriFunction}.
     * Fail-fast: returns the first {@code Failure} encountered.
     *
     * @param <V1>     value type of the first try
     * @param <V2>     value type of the second try
     * @param <V3>     value type of the third try
     * @param <R>      result value type
     * @param t1       first try; must not be {@code null}
     * @param t2       second try; must not be {@code null}
     * @param t3       third try; must not be {@code null}
     * @param combiner function applied to the three values; must not be {@code null}
     * @return {@code Success(combiner(v1, v2, v3))} if all succeed, otherwise the first {@code Failure}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, R> Try<R> zipWith3(
            Try<? extends V1> t1,
            Try<? extends V2> t2,
            Try<? extends V3> t3,
            TriFunction<? super V1, ? super V2, ? super V3, ? extends R> combiner) {
        Objects.requireNonNull(t1, "t1");
        Objects.requireNonNull(t2, "t2");
        Objects.requireNonNull(t3, "t3");
        Objects.requireNonNull(combiner, "combiner");
        if (t1 instanceof Failure<?> f) return Try.failure(f.cause());
        if (t2 instanceof Failure<?> f) return Try.failure(f.cause());
        if (t3 instanceof Failure<?> f) return Try.failure(f.cause());
        V1 v1 = ((Success<? extends V1>) t1).value();
        V2 v2 = ((Success<? extends V2>) t2).value();
        V3 v3 = ((Success<? extends V3>) t3).value();
        R result;
        try {
            result = combiner.apply(v1, v2, v3);
        } catch (Throwable t) {
            return Try.failure(t);
        }
        return Try.success(result);
    }

    // ---------- zipWith / map2 / map3 ----------

    /**
     * Combines the value of this {@code Try} with the value of {@code other}.
     * Fail-fast: returns the first {@code Failure} encountered, this {@code Try} before
     * {@code other}.
     *
     * @param <B>      value type of {@code other}
     * @param <R>      result value type
     * @param other    the {@code Try} to combine with; must not be {@code null}
     * @param combiner function applied to both values; must not be {@code null};
     *                 an exception it throws becomes a {@code Failure}
     * @return {@code Success(combiner(value, b))} if both are {@code Success}, otherwise the first
     *         {@code Failure}
     * @throws NullPointerException if {@code other} or {@code combiner} is {@code null}
     */
    default <B, R> Try<R> zipWith(
            Try<? extends B> other,
            BiFunction<? super Value, ? super B, ? extends R> combiner) {
        Objects.requireNonNull(other, "other");
        Objects.requireNonNull(combiner, "combiner");
        return map2(this, other, combiner);
    }

    /**
     * Combines two {@code Try} values using a {@link BiFunction}.
     * Fail-fast: returns the first {@code Failure} encountered.
     *
     * @param <V1>     value type of the first try
     * @param <V2>     value type of the second try
     * @param <R>      result value type
     * @param t1       first try; must not be {@code null}
     * @param t2       second try; must not be {@code null}
     * @param combiner function applied to both values; must not be {@code null};
     *                 an exception it throws becomes a {@code Failure}
     * @return {@code Success(combiner(v1, v2))} if both are {@code Success}, otherwise the first
     *         {@code Failure}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, R> Try<R> map2(
            Try<? extends V1> t1,
            Try<? extends V2> t2,
            BiFunction<? super V1, ? super V2, ? extends R> combiner) {
        Objects.requireNonNull(t1, "t1");
        Objects.requireNonNull(t2, "t2");
        Objects.requireNonNull(combiner, "combiner");
        return switch (t1) {
            case Failure<? extends V1> f -> Try.failure(f.cause());
            case Success<? extends V1> s1 -> switch (t2) {
                case Failure<? extends V2> f -> Try.failure(f.cause());
                case Success<? extends V2> s2 -> {
                    try {
                        yield Try.success(combiner.apply(s1.value(), s2.value()));
                    } catch (Throwable t) {
                        yield Try.failure(t);
                    }
                }
            };
        };
    }

    /**
     * Alias for {@link #zipWith3}, with the name that {@link Option#map3} uses.
     *
     * @param <V1>     value type of the first try
     * @param <V2>     value type of the second try
     * @param <V3>     value type of the third try
     * @param <R>      result value type
     * @param t1       first try; must not be {@code null}
     * @param t2       second try; must not be {@code null}
     * @param t3       third try; must not be {@code null}
     * @param combiner function applied to the three values; must not be {@code null};
     *                 an exception it throws becomes a {@code Failure}
     * @return {@code Success(combiner(v1, v2, v3))} if all three are {@code Success}, otherwise the
     *         first {@code Failure}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, R> Try<R> map3(
            Try<? extends V1> t1,
            Try<? extends V2> t2,
            Try<? extends V3> t3,
            TriFunction<? super V1, ? super V2, ? super V3, ? extends R> combiner) {
        return zipWith3(t1, t2, t3, combiner);
    }

    // ---------- zip4 ----------

    /**
     * Combines four {@code Try} values into a single {@code Try} containing a {@link Tuple4}.
     * Fail-fast: returns the first {@code Failure} encountered.
     *
     * @param <V1> value type of the first try
     * @param <V2> value type of the second try
     * @param <V3> value type of the third try
     * @param <V4> value type of the fourth try
     * @param t1   first try; must not be {@code null}
     * @param t2   second try; must not be {@code null}
     * @param t3   third try; must not be {@code null}
     * @param t4   fourth try; must not be {@code null}
     * @return {@code Success(Tuple4(v1,v2,v3,v4))} if all four succeed, otherwise the first {@code Failure}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, V4> Try<Tuple4<V1, V2, V3, V4>> zip4(
            Try<? extends V1> t1,
            Try<? extends V2> t2,
            Try<? extends V3> t3,
            Try<? extends V4> t4) {
        Objects.requireNonNull(t1, "t1");
        Objects.requireNonNull(t2, "t2");
        Objects.requireNonNull(t3, "t3");
        Objects.requireNonNull(t4, "t4");
        if (t1 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        if (t2 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        if (t3 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        if (t4 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        V1 v1 = ((Success<? extends V1>) t1).value();
        V2 v2 = ((Success<? extends V2>) t2).value();
        V3 v3 = ((Success<? extends V3>) t3).value();
        V4 v4 = ((Success<? extends V4>) t4).value();
        return Try.success(new Tuple4<>(v1, v2, v3, v4));
    }

    /**
     * Combines four {@code Try} values using a {@link QuadFunction}.
     * Fail-fast: returns the first {@code Failure} encountered.
     * If the combiner throws, the exception is captured as a {@code Failure}.
     *
     * @param <V1>     value type of the first try
     * @param <V2>     value type of the second try
     * @param <V3>     value type of the third try
     * @param <V4>     value type of the fourth try
     * @param <R>      result value type
     * @param t1       first try; must not be {@code null}
     * @param t2       second try; must not be {@code null}
     * @param t3       third try; must not be {@code null}
     * @param t4       fourth try; must not be {@code null}
     * @param combiner function applied to the four values; must not be {@code null}
     * @return {@code Success(combiner(v1,v2,v3,v4))} if all succeed, otherwise the first {@code Failure}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, V4, R> Try<R> zipWith4(
            Try<? extends V1> t1,
            Try<? extends V2> t2,
            Try<? extends V3> t3,
            Try<? extends V4> t4,
            QuadFunction<? super V1, ? super V2, ? super V3, ? super V4, ? extends R> combiner) {
        Objects.requireNonNull(t1, "t1");
        Objects.requireNonNull(t2, "t2");
        Objects.requireNonNull(t3, "t3");
        Objects.requireNonNull(t4, "t4");
        Objects.requireNonNull(combiner, "combiner");
        if (t1 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        if (t2 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        if (t3 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        if (t4 instanceof Failure<?> f) {
            return Try.failure(f.cause());
        }
        V1 v1 = ((Success<? extends V1>) t1).value();
        V2 v2 = ((Success<? extends V2>) t2).value();
        V3 v3 = ((Success<? extends V3>) t3).value();
        V4 v4 = ((Success<? extends V4>) t4).value();
        R result;
        try {
            result = combiner.apply(v1, v2, v3, v4);
        } catch (Throwable t) {
            return Try.failure(t);
        }
        return Try.success(result);
    }

}
