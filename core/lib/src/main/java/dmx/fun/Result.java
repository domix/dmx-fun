package dmx.fun;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collector;
import java.util.stream.Gatherer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;


/**
 * A generic sealed interface representing a result type that can either be a successful value
 * ({@link Result.Ok}) or an error ({@link Result.Err}).
 * This is a common functional programming construct that allows for
 * handling both success and error cases in a unified type.
 *
 * <p>This interface is {@link NullMarked}: all types are non-null by default.
 * {@code Ok.value} is guaranteed non-null; use {@link Option} inside the value type
 * to model an optional successful result.
 *
 * @param <Value> the type of the value contained in a successful result
 * @param <Error> the type of the error contained in an erroneous result
 */
@NullMarked
public sealed interface Result<Value, Error> extends Bicontainer<Value, Error> permits Result.Ok, Result.Err {
    /**
     * Represents a successful result containing a value of type {@code Value}.
     * <p>
     * This record implements the {@link Result} interface and indicates the "Ok" variant
     * of a result. It encapsulates a non-null value that represents a successful computation
     * or action. To model a successful result with no meaningful value use {@code Result<Void, Error>};
     * for an optional value use {@code Result<Option<Value>, Error>}.
     *
     * @param <Value> the type of the value contained in the successful result
     * @param <Error> the type of the error contained in the erroneous result, unused here
     * @param value   the non-null value that represents the successful result;
     *                passing {@code null} throws {@link NullPointerException}
     */
    record Ok<Value, Error>(Value value) implements Result<Value, Error> {
        /**
         * Compact canonical constructor — validates that {@code value} is non-null.
         *
         * @throws NullPointerException if {@code value} is {@code null}
         */
        public Ok {
            Objects.requireNonNull(value, "Ok value must not be null");
        }
    }

    /**
     * Represents an erroneous result containing an error of type {@code Error}.
     * <p>
     * This record implements the {@link Result} interface and represents the "Err" variant
     * of a result. It encapsulates an error value that indicates a failed computation or action.
     *
     * @param <Value> the type of the value contained in a successful result, unused here
     * @param <Error> the type of the error contained in the erroneous result
     * @param error   the non-null error value that represents the erroneous result;
     *                passing {@code null} throws {@link NullPointerException}
     */
    record Err<Value, Error>(Error error) implements Result<Value, Error> {
        /**
         * Compact canonical constructor — validates that {@code error} is non-null.
         *
         * @throws NullPointerException if {@code error} is {@code null}
         */
        public Err {
            Objects.requireNonNull(error, "Err error must not be null");
        }
    }

    /**
     * A typed container holding the two partitions produced by {@link #partitioningBy()}.
     *
     * @param <V>    the value type of the {@code Ok} elements
     * @param <E>    the error type of the {@code Err} elements
     * @param oks    an unmodifiable list of values extracted from {@code Ok} elements, in encounter order
     * @param errors an unmodifiable list of errors extracted from {@code Err} elements, in encounter order
     */
    record Partition<V, E>(List<V> oks, List<E> errors) {
        /** Defensively copies both lists and null-checks them. */
        public Partition {
            Objects.requireNonNull(oks, "oks");
            Objects.requireNonNull(errors, "errors");
            oks = List.copyOf(oks);
            errors = List.copyOf(errors);
        }
    }


    /**
     * Creates a {@link Result} instance representing a successful result with the given value.
     * This method is used to indicate that a computation or action has succeeded.
     *
     * @param <Value> the type of the value contained in the successful result
     * @param <Error> the type of the error that would be contained in an erroneous result
     * @param value   the non-null value to encapsulate in the successful result
     * @return a {@link Result} instance of type {@code Ok<Value, Error>} containing the provided value
     * @throws NullPointerException if {@code value} is {@code null}
     */
    static <Value, Error> Result<Value, Error> ok(Value value) {
        return new Ok<>(value);
    }

    /**
     * Creates an instance of {@code Ok} representing a successful result.
     *
     * @param <Value>           the type of the value in the success case
     * @param <Error>           the type of the error in the error case
     * @param value             the value to be wrapped in the {@code Ok} instance
     * @param errorClassIgnored the class object of the error type, ignored in this method
     * @return an {@code Ok} instance containing the provided value
     * @deprecated This overload exists only as a type-inference aid and is no longer needed.
     * Use {@link #ok(Object)} with an explicit type witness or a typed variable instead:
     * {@code Result.<Value, Error>ok(value)} or {@code Result<Value, Error> r = Result.ok(value)}
     */
    @Deprecated(forRemoval = true)
    static <Value, Error> Result<Value, Error> ok(Value value, Class<Error> errorClassIgnored) {
        return new Ok<>(value);
    }

    /**
     * Creates a {@link Result} instance representing an erroneous result with the given error value.
     * This method is used to indicate that a computation or action has failed.
     *
     * @param <Value> the type of the value that would be contained in a successful result, unused here
     * @param <Error> the type of the error contained in the erroneous result
     * @param error   the non-null error value to encapsulate in the erroneous result
     * @return a {@link Result} instance of type {@code Err<Value, Error>} containing the provided error
     * @throws NullPointerException if {@code error} is {@code null}
     */
    static <Value, Error> Result<Value, Error> err(Error error) {
        return new Err<>(error);
    }

    /**
     * Creates and returns a new result instance representing an error state.
     *
     * @param error             The error to be encapsulated in the result.
     * @param classValueIgnored The ignored class type of the value, typically used for type inference.
     * @param <Value>           The type of the value that would have been contained in a success state.
     * @param <Error>           The type of the error being represented.
     * @return A result instance representing an error state containing the provided error.
     * @deprecated This overload exists only as a type-inference aid and is no longer needed.
     * Use {@link #err(Object)} with an explicit type witness or a typed variable instead:
     * {@code Result.<Value, Error>err(error)} or {@code Result<Value, Error> r = Result.err(error)}
     */
    @Deprecated(forRemoval = true)
    static <Value, Error> Result<Value, Error> err(Error error, Class<Value> classValueIgnored) {
        return new Err<>(error);
    }

    /** Returns {@code true} if this instance is the success ({@link Ok}) variant. */
    @Override
    default boolean isSuccess() {
        return this instanceof Ok;
    }

    /**
     * Returns {@code true} if this instance is the error ({@link Err}) variant.
     *
     * @return {@code true} for {@code Err}, {@code false} for {@code Ok}
     */
    default boolean isError() {
        return !isSuccess();
    }

    /**
     * Checks if the current instance represents a successful result.
     *
     * @return {@code true} if the current instance is of type {@code Ok}, indicating success;
     * {@code false} otherwise.
     */
    default boolean isOk() {
        return isSuccess();
    }

    /**
     * Retrieves the value contained within this {@code Result} instance if it represents a successful result.
     * If the instance represents an erroneous result, this method throws a {@code NoSuchElementException}.
     *
     * @return the non-null value contained in the successful result
     * @throws NoSuchElementException if the instance represents an erroneous result
     */
    default Value get() {
        return switch (this) {
            case Ok<Value, Error> ok -> ok.value();
            case Err<Value, Error> _ -> throw new NoSuchElementException("No value present. This Result is an Error.");
        };
    }

    /**
     * Retrieves the error value of the current instance if it is an Err.
     * If the instance is an Ok, calling this method will throw a NoSuchElementException.
     *
     * @return the error value of the instance if it is an Err.
     * @throws NoSuchElementException if the instance is an Ok.
     */
    default Error getError() {
        return switch (this) {
            case Err<Value, Error> err -> err.error();
            case Ok<Value, Error> _ -> throw new NoSuchElementException("No error present.");
        };
    }

    /**
     * Returns the success value if present, or {@code null} otherwise.
     *
     * <p>Declared here, and not only in the package-private parent interface, so that libraries
     * that look up getters by reflection find a public method.
     *
     * @return the success value, or {@code null} if this is an {@code Err}
     */
    @Override
    default @Nullable Value getOrNull() {
        return Bicontainer.super.getOrNull();
    }

    /**
     * Transforms the value of a successful {@code Result} instance using the provided mapping function.
     * If the {@code Result} instance represents an error, the error remains unchanged.
     *
     * @param <NewValue> the type of the value after applying the mapping function
     * @param mapper     the function to apply to the value of the successful result
     * @return a new {@code Result} instance, containing the mapped value if the original instance
     * was successful, or the same error if the original instance was an error
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    default <NewValue> Result<NewValue, Error> map(Function<Value, NewValue> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Ok<Value, Error> ok -> Result.ok(mapper.apply(ok.value()));
            case Err<Value, Error> err -> Result.err(err.error());
        };
    }

    /**
     * Transforms the error value of an erroneous {@code Result} instance using the provided mapping function.
     * If the {@code Result} instance represents success, the value remains unchanged.
     *
     * @param <NewError> the type of the error after applying the mapping function
     * @param mapper     the function to apply to the error of the erroneous result
     * @return a new {@code Result} instance, containing the transformed error if the original instance
     * was an error, or the same value if the original instance was successful
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    default <NewError> Result<Value, NewError> mapError(Function<Error, NewError> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Ok<Value, Error> ok -> Result.ok(ok.value());
            case Err<Value, Error> err -> Result.err(mapper.apply(err.error()));
        };
    }

    /**
     * Applies the given mapping function to the value of a successful {@code Result} instance
     * and returns the resulting {@code Result}. If the instance represents an error, the error
     * is propagated without applying the mapping function.
     *
     * @param <NewValue> the type of the value in the resulting {@code Result} after applying the mapping function
     * @param mapper     the function to apply to the value of the successful {@code Result} to produce a new {@code Result}
     * @return a new {@code Result} instance returned by applying the mapping function to the value if the original instance
     * was successful, or the same error if the original instance was an error
     * @throws NullPointerException if {@code mapper} is {@code null}
     */
    default <NewValue> Result<NewValue, Error> flatMap(Function<Value, Result<NewValue, Error>> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Ok<Value, Error> ok -> Objects.requireNonNull(mapper.apply(ok.value()), "mapper returned null");
            case Err<Value, Error> err -> Result.err(err.error());
        };
    }

    /**
     * Maps the value of a successful {@code Result} with a function that <em>may throw</em>,
     * folding any thrown {@link Throwable} into the error channel via {@code exceptionToError}.
     * If the instance is an error, the error is propagated and {@code mapper} is never invoked.
     *
     * <p>Unlike {@link #map(Function) map}, whose mapper must not throw (an exception would
     * escape the call), {@code mapCatching} runs the mapper inside a try/catch and converts a
     * throw into {@code Err}. Unlike {@link #flatMap(Function) flatMap}, the mapper returns a
     * plain value rather than another {@code Result} — it is the convenience for
     * {@code flatMap(v -> Try.of(() -> mapper.apply(v)).toResult().mapError(exceptionToError))}.
     *
     * <p>The mapper is a {@link CheckedFunction}, so it may declare <em>checked</em>
     * exceptions (e.g. a parser or I/O call) and still be passed as a lambda or method
     * reference. {@link Throwable} is caught (matching {@code Try.of}). Because
     * {@code Ok} rejects a {@code null} value, a {@code mapper} that returns {@code null}
     * surfaces as a caught {@link NullPointerException} and is mapped through
     * {@code exceptionToError} like any other failure.
     *
     * <p>Example:
     * <pre>{@code
     * Result<Config, AppError> loaded = pathResult
     *     .mapCatching(path -> parseConfig(path),   // parseConfig may throw IOException
     *                  AppError::fromThrowable);
     * }</pre>
     *
     * @param <NewValue>       the type of the value after applying the mapping function
     * @param mapper           the function to apply to the success value; may throw, including
     *                         checked exceptions
     * @param exceptionToError function mapping a thrown {@link Throwable} to the error type
     * @return {@code Ok(mapper(value))} on success, {@code Err(exceptionToError(t))} if the
     * mapper throws, or the original error if this instance is an error
     * @throws NullPointerException if {@code mapper} or {@code exceptionToError} is {@code null}
     */
    default <NewValue> Result<NewValue, Error> mapCatching(
        CheckedFunction<Value, NewValue> mapper,
        Function<Throwable, Error> exceptionToError
    ) {
        Objects.requireNonNull(mapper, "mapper");
        Objects.requireNonNull(exceptionToError, "exceptionToError");
        return switch (this) {
            case Ok<Value, Error> ok -> {
                try {
                    yield Result.ok(mapper.apply(ok.value()));
                } catch (Throwable t) {
                    yield Result.err(exceptionToError.apply(t));
                }
            }
            case Err<Value, Error> err -> Result.err(err.error());
        };
    }

    /**
     * Executes the given action if the current {@code Result} instance represents a successful result.
     * If the instance is of type {@code Ok}, the provided action is applied to the contained value.
     * In both cases, the original {@code Result} instance is returned unchanged.
     *
     * @param action a {@link Consumer} that accepts the value contained in a successful result
     * @return the original {@code Result} instance
     * @throws NullPointerException if {@code action} is {@code null}
     */
    default Result<Value, Error> peek(Consumer<Value> action) {
        Objects.requireNonNull(action, "action");
        if (this instanceof Ok<Value, Error>(Value value)) {
            action.accept(value);
        }
        return this;
    }

    /**
     * Executes the given action if the current {@code Result} instance represents an erroneous result.
     * If the instance is of type {@code Err}, the provided action is applied to the contained error value.
     * In both cases, the original {@code Result} instance is returned unchanged.
     *
     * @param action a {@link Consumer} that accepts the error contained in an erroneous result
     * @return the original {@code Result} instance
     * @throws NullPointerException if {@code action} is {@code null}
     */
    default Result<Value, Error> peekError(Consumer<Error> action) {
        Objects.requireNonNull(action, "action");
        if (this instanceof Err<Value, Error>(Error error)) {
            action.accept(error);
        }
        return this;
    }

    /**
     * Filters the current result based on the specified predicate.
     * If the result is an instance of Ok and the predicate returns false for the value,
     * a new error result is returned with the specified error value.
     * If the current result does not match Ok or the predicate evaluates to true,
     * the current result is returned unchanged.
     *
     * @param predicate    the condition to test the value of the result
     * @param errorIfFalse the error to return if the predicate evaluates to false
     * @return the current result if it is not an Ok instance or the predicate evaluates to true,
     * otherwise a new error result with the specified error value
     * @throws NullPointerException if {@code predicate} or {@code errorIfFalse} is {@code null}
     */
    default Result<Value, Error> filter(Predicate<Value> predicate, Error errorIfFalse) {
        Objects.requireNonNull(predicate, "predicate");
        Objects.requireNonNull(errorIfFalse, "errorIfFalse");
        if (this instanceof Ok<Value, Error>(Value value)) {
            return predicate.test(value) ? this : Result.err(errorIfFalse);
        }
        return this;
    }

    /**
     * Filters the current result by applying a given predicate to its value.
     * If the result is of type Ok and the predicate evaluates to false,
     * the method transforms it into an Err with the error provided by the errorIfFalse function.
     * If the predicate evaluates to true or the result is already of type Err, the original result is returned.
     *
     * @param predicate    the condition to be evaluated on the value wrapped by the Ok result.
     * @param errorIfFalse a function to generate an error if the predicate evaluates to false.
     * @return a filtered result, returning the same instance if the predicate evaluates to true or the result is Err;
     * otherwise, returns an Err with the provided error value.
     * @throws NullPointerException if {@code predicate} or {@code errorIfFalse} is {@code null}
     */
    default Result<Value, Error> filter(Predicate<Value> predicate, Function<Value, Error> errorIfFalse) {
        Objects.requireNonNull(predicate, "predicate");
        Objects.requireNonNull(errorIfFalse, "errorIfFalse");
        if (this instanceof Ok<Value, Error>(Value value)) {
            return predicate.test(value) ? this : Result.err(errorIfFalse.apply(value));
        }
        return this;
    }

    // ---------- Recovery and fallback ----------

    /**
     * Converts an erroneous {@code Result} into a successful one by applying the given rescue function
     * to the contained error. If this instance is already {@code Ok}, it is returned unchanged.
     *
     * @param rescue a function that maps the error value to a recovery value; must not return {@code null}
     * @return an {@code Ok} result with the recovered value, or the original {@code Ok} if already successful
     * @throws NullPointerException if {@code rescue} is null or if {@code rescue} returns {@code null}
     */
    default Result<Value, Error> recover(Function<Error, Value> rescue) {
        Objects.requireNonNull(rescue, "rescue");
        return switch (this) {
            case Ok<Value, Error> ok -> ok;
            case Err<Value, Error> err -> Result.ok(Objects.requireNonNull(rescue.apply(err.error()), "rescue returned null"));
        };
    }

    /**
     * Converts an erroneous {@code Result} into a new {@code Result} by applying the given rescue function
     * to the contained error. Unlike {@link #recover}, the rescue function may itself return an {@code Err}.
     * If this instance is already {@code Ok}, it is returned as an {@code Ok} of the new error type.
     *
     * @param <E2>   the error type of the resulting {@code Result}
     * @param rescue a function that maps the error to a new {@code Result}; must not return {@code null}
     * @return the result of applying {@code rescue} to the error, or an {@code Ok} wrapping the original value
     * @throws NullPointerException if {@code rescue} is null or if {@code rescue} returns {@code null}
     */
    default <E2> Result<Value, E2> recoverWith(Function<Error, Result<Value, E2>> rescue) {
        Objects.requireNonNull(rescue, "rescue");
        return switch (this) {
            case Ok<Value, Error> ok -> Result.ok(ok.value());
            case Err<Value, Error> err -> Objects.requireNonNull(rescue.apply(err.error()), "rescue returned null");
        };
    }

    /**
     * Returns this {@code Result} if it is {@code Ok}, otherwise returns {@code alternative}.
     *
     * @param alternative the fallback {@code Result} to return when this is {@code Err};
     *                    must not be {@code null}
     * @return this instance if {@code Ok}, otherwise {@code alternative}
     * @throws NullPointerException if {@code alternative} is null
     */
    @SuppressWarnings("unchecked")
    default Result<Value, Error> orElse(Result<? extends Value, ? extends Error> alternative) {
        Objects.requireNonNull(alternative, "alternative");
        return isOk() ? this : (Result<Value, Error>) alternative;
    }

    /**
     * Returns this {@code Result} if it is {@code Ok}, otherwise evaluates and returns
     * the supplier's result. The supplier is <em>not</em> called when this instance is {@code Ok}.
     *
     * @param alternative a lazy supplier of a fallback {@code Result}; must not return {@code null}
     * @return this instance if {@code Ok}, or the result of {@code alternative.get()} if {@code Err}
     * @throws NullPointerException if {@code alternative} is null or returns {@code null}
     */
    @SuppressWarnings("unchecked")
    default Result<Value, Error> orElse(Supplier<? extends Result<? extends Value, ? extends Error>> alternative) {
        Objects.requireNonNull(alternative, "alternative");
        if (isOk()) {
            return this;
        }
        return (Result<Value, Error>) Objects.requireNonNull(alternative.get(), "alternative returned null");
    }

    /**
     * Applies a function to the error of an erroneous result and returns the produced {@code Result}.
     * If this instance is {@code Ok}, it is propagated unchanged (with a potentially different error type).
     * This is the dual of {@link #flatMap}: it operates on the error channel instead of the value channel.
     *
     * @param <E2>   the error type of the resulting {@code Result}
     * @param mapper a function that maps the current error to a new {@code Result}; must not return {@code null}
     * @return the mapped result for {@code Err}, or the original value wrapped as {@code Ok} for {@code Ok}
     * @throws NullPointerException if {@code mapper} is null or if {@code mapper} returns {@code null}
     */
    default <E2> Result<Value, E2> flatMapError(Function<Error, Result<Value, E2>> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Ok<Value, Error> ok -> Result.ok(ok.value());
            case Err<Value, Error> err -> Objects.requireNonNull(mapper.apply(err.error()), "mapper returned null");
        };
    }

    /**
     * Swaps the {@code Ok} and {@code Err} channels of this {@code Result}.
     * An {@code Ok(value)} becomes {@code Err(value)} and an {@code Err(error)} becomes {@code Ok(error)}.
     *
     * @return a {@code Result} with the value and error channels exchanged
     */
    default Result<Error, Value> swap() {
        return switch (this) {
            case Ok<Value, Error> ok -> Result.err(ok.value());
            case Err<Value, Error> err -> Result.ok(err.error());
        };
    }

    /**
     * Returns the value of this {@code Ok}, or applies {@code errorMapper} to the contained error
     * and returns the result. Unlike {@link #getOrElseGet(Supplier)}, the fallback function receives
     * the error value, which is useful for deriving a default from the error itself.
     *
     * <p>This method is intentionally named differently from {@link #getOrElseGet(Supplier)} to avoid
     * overload ambiguity when passing a null literal or a Groovy/Kotlin closure.
     *
     * @param errorMapper a function that maps the error to a fallback value
     * @return the contained value if {@code Ok}, or the result of {@code errorMapper} if {@code Err}
     */
    default Value getOrElseGetWithError(Function<Error, Value> errorMapper) {
        Objects.requireNonNull(errorMapper, "errorMapper");
        return switch (this) {
            case Ok<Value, Error> ok -> ok.value();
            case Err<Value, Error> err -> Objects.requireNonNull(errorMapper.apply(err.error()), "errorMapper returned null");
        };
    }

    // ---------- Interoperability: Result <-> Option / Try ----------

    /**
     * Converts the current result into a {@code Try} instance. If the current
     * result represents a success, the returned {@code Try} will contain the
     * success value. If the current result represents an error, the specified
     * function is used to transform the error into a {@link Throwable}, and
     * the resulting {@code Try} will represent a failure.
     *
     * @param errorToThrowable a {@link Function} that converts the error type
     *                         to a {@link Throwable}. Must not return null.
     * @return a {@code Try} instance representing a success or failure
     * based on the state of the current result.
     * @throws NullPointerException if {@code errorToThrowable} is null or
     *                              if {@code errorToThrowable.apply()}
     *                              returns null.
     */
    default Try<Value> toTry(Function<? super Error, ? extends Throwable> errorToThrowable) {
        Objects.requireNonNull(errorToThrowable, "errorToThrowable");
        return switch (this) {
            case Ok<Value, Error> ok -> Try.success(ok.value());
            case Err<Value, Error> err -> Try.failure(
                Objects.requireNonNull(errorToThrowable.apply(err.error()), "errorToThrowable returned null")
            );
        };
    }

    /**
     * Converts this {@code Result} into an already-completed {@link CompletableFuture}.
     *
     * <p>If this is {@code Ok}, returns a future completed normally with the value.
     * If this is {@code Err}, returns a future completed exceptionally with a
     * {@link NoSuchElementException} whose message includes the string representation
     * of the error — consistent with the behaviour of {@link #get()}.
     *
     * <p>Use {@link #toFuture(Function)} when you need full control over the exception type.
     *
     * @return a completed {@code CompletableFuture<Value>}
     */
    default CompletableFuture<Value> toFuture() {
        return switch (this) {
            case Ok<Value, Error>  ok  -> CompletableFuture.completedFuture(ok.value());
            case Err<Value, Error> err -> CompletableFuture.failedFuture(
                new NoSuchElementException("Result is Err: " + err.error())
            );
        };
    }

    /**
     * Converts this {@code Result} into an already-completed {@link CompletableFuture},
     * using {@code errorMapper} to convert the error value into a {@link Throwable} when
     * this is {@code Err}.
     *
     * <p>If this is {@code Ok}, returns a future completed normally with the value.
     * If this is {@code Err}, applies {@code errorMapper} to the error and returns a
     * future completed exceptionally with the result.
     *
     * @param errorMapper a function that converts the error value to a {@link Throwable};
     *                    must not be {@code null} and must not return {@code null}
     * @return a completed {@code CompletableFuture<Value>}
     * @throws NullPointerException if {@code errorMapper} is {@code null} or returns {@code null}
     */
    default CompletableFuture<Value> toFuture(Function<? super Error, ? extends Throwable> errorMapper) {
        Objects.requireNonNull(errorMapper, "errorMapper");
        return switch (this) {
            case Ok<Value, Error>  ok  -> CompletableFuture.completedFuture(ok.value());
            case Err<Value, Error> err -> CompletableFuture.failedFuture(
                Objects.requireNonNull(errorMapper.apply(err.error()), "errorMapper returned null")
            );
        };
    }

    /**
     * Converts this {@code Result} to an {@link Either}.
     *
     * <p>{@code Ok(v)} maps to {@code Either.right(v)}; {@code Err(e)} maps to
     * {@code Either.left(e)}. The resulting {@code Either<Error, Value>} preserves
     * the right-bias convention: the success value is on the right track.
     *
     * @return an {@code Either<Error, Value>} representing this result
     */
    default Either<Error, Value> toEither() {
        return switch (this) {
            case Ok<Value, Error>  ok  -> Either.right(ok.value());
            case Err<Value, Error> err -> Either.left(err.error());
        };
    }

    /**
     * Converts this {@code Result} to a standard {@link Optional Optional&lt;V&gt;}.
     *
     * <p>{@link Result.Ok Ok(v)} maps to {@code Optional.of(v)} — the value is guaranteed non-null
     * by {@link Ok}'s compact constructor;
     * {@link Result.Err Err(e)} maps to {@link Optional#empty()}, silently discarding the
     * error value. This is a <em>partial</em> inverse of
     * {@link #fromOptional(Optional) fromOptional}: while {@code fromOptional} can produce
     * both {@code Ok} and {@code Err}, {@code toOptional} is not a true inverse because
     * {@code Err} information is permanently lost — calling
     * {@code fromOptional(result.toOptional())} cannot recover the original {@code Err}.
     *
     * <p>Use {@link #toOption()} to convert to the dmx-fun {@link Option} type instead.
     *
     * <p>Example:
     * <pre>{@code
     * Result.ok("hello").toOptional();    // Optional.of("hello")
     * Result.err("oops").toOptional();    // Optional.empty()
     * }</pre>
     *
     * @return {@code Optional.of(value)} if this is {@code Ok}, or {@code Optional.empty()}
     *         if this is {@code Err}
     */
    default Optional<Value> toOptional() {
        return switch (this) {
            case Ok<Value, Error>  ok  -> Optional.of(ok.value());
            case Err<Value, Error> _   -> Optional.empty();
        };
    }

    /**
     * Converts an {@link Option} to a {@link Result}.
     *
     * @param <V>         The type of the value contained in the {@link Option}.
     * @param <E>         The type of the error value used in the {@link Result}.
     * @param opt         The {@link Option} to convert. Must not be null.
     * @param errorIfNone The error value to return if the {@link Option} is empty.
     * @return A {@link Result} that wraps the value from the {@link Option} if it is defined,
     * or an error containing {@code errorIfNone} if the {@link Option} is empty.
     * @throws NullPointerException if {@code opt} or {@code errorIfNone} is {@code null}
     */
    static <V, E> Result<V, E> fromOption(Option<? extends V> opt, E errorIfNone) {
        Objects.requireNonNull(opt, "opt");
        Objects.requireNonNull(errorIfNone, "errorIfNone");
        return switch (opt) {
            case Option.Some<? extends V> s -> Result.ok(s.value());
            case Option.None<? extends V> _ -> Result.err(errorIfNone);
        };
    }

    /**
     * Converts a Try instance into a Result instance.
     *
     * @param <V> the type of the value contained in the Try instance
     * @param t   the Try instance to be converted; must not be null
     * @return a Result instance that represents either the success or failure of the given Try instance
     */
    static <V> Result<V, Throwable> fromTry(Try<V> t) {
        Objects.requireNonNull(t, "t");
        return t.toResult();
    }

    /**
     * Converts a {@link Optional} into a {@link Result}.
     * If the {@code Optional} contains a value, returns {@code Ok} with that value.
     * If the {@code Optional} is empty, returns {@code Err} with a {@link NoSuchElementException}.
     *
     * @param <V>      the value type
     * @param optional the {@code Optional} to convert; must not be {@code null}
     * @return {@code Ok(value)} if the {@code Optional} is present,
     *         or {@code Err(NoSuchElementException)} if empty
     * @throws NullPointerException if {@code optional} is {@code null}
     */
    static <V> Result<V, NoSuchElementException> fromOptional(Optional<? extends V> optional) {
        Objects.requireNonNull(optional, "optional");

        return optional.<Result<V, NoSuchElementException>>map(Result::ok)
            .orElseGet(() -> Result.err(new NoSuchElementException("Optional is empty")));
    }

    // ---------- CompletableFuture interop ----------

    /**
     * Converts a {@link CompletableFuture} into a {@code Result} by blocking until the future
     * completes.
     *
     * <p>If the future completes normally, returns {@code Ok(value)}.
     * If the future completes exceptionally, the {@link java.util.concurrent.CompletionException} wrapper is
     * unwrapped and the original cause is stored as {@code Err(cause)}.
     * If the future was cancelled, returns {@code Err(CancellationException)}.
     *
     * @param <V>    the type of the future's value
     * @param future the {@code CompletableFuture} to convert; must not be {@code null}
     * @return {@code Ok(value)} on normal completion, or {@code Err(cause)} otherwise
     * @throws NullPointerException if {@code future} is {@code null}
     */
    static <V> Result<V, Throwable> fromFuture(CompletableFuture<? extends V> future) {
        return Try.<V>fromFuture(future).toResult();
    }

    /**
     * Converts an {@link Either} into a {@code Result}.
     *
     * <p>{@code Either.right(v)} maps to {@code Result.ok(v)};
     * {@code Either.left(e)} maps to {@code Result.err(e)}.
     * This is the inverse of {@link #toEither()}, completing the bidirectional bridge
     * between {@code Result} and {@code Either}.
     *
     * <p>Example:
     * <pre>{@code
     * Either<String, Integer> right = Either.right(42);
     * Result<Integer, String> ok = Result.fromEither(right);
     * // Result.ok(42)
     *
     * Either<String, Integer> left = Either.left("not found");
     * Result<Integer, String> err = Result.fromEither(left);
     * // Result.err("not found")
     * }</pre>
     *
     * @param <V>    the right (success) type of the {@code Either}
     * @param <E>    the left (error) type of the {@code Either}
     * @param either the {@code Either} to convert; must not be {@code null}
     * @return {@code Result.ok(right)} if the {@code Either} is right, or
     *         {@code Result.err(left)} if it is left
     * @throws NullPointerException if {@code either} is {@code null}
     */
    static <V, E> Result<V, E> fromEither(Either<? extends E, ? extends V> either) {
        Objects.requireNonNull(either, "either");
        return either.isRight()
            ? Result.ok(either.getRight())
            : Result.err(either.getLeft());
    }

    // ---------- sequence / traverse ----------

    /**
     * Transforms an iterable of {@code Result<V, E>} into a single {@code Result<List<V>, E>}.
     * If any element is an {@code Err}, that error is returned immediately (fail-fast).
     * If all elements are {@code Ok}, returns {@code Ok} containing an unmodifiable list of values
     * in encounter order.
     *
     * @param <V>     the value type
     * @param <E>     the error type
     * @param results the iterable of results; must not be {@code null} and must not contain {@code null} elements
     * @return {@code Ok(List<V>)} if all elements are {@code Ok}, or the first {@code Err} encountered
     * @throws NullPointerException if {@code results} is {@code null} or contains a {@code null} element
     */
    static <V, E> Result<List<V>, E> sequence(Iterable<Result<V, E>> results) {
        Objects.requireNonNull(results, "results");
        return sequence(StreamSupport.stream(results.spliterator(), false));
    }

    /**
     * Transforms a stream of {@code Result<V, E>} into a single {@code Result<List<V>, E>}.
     * If any element is an {@code Err}, that error is returned immediately (fail-fast) and the
     * stream is closed. If all elements are {@code Ok}, returns {@code Ok} containing an
     * unmodifiable list of values in encounter order.
     *
     * @param <V>     the value type
     * @param <E>     the error type
     * @param results the stream of results; must not be {@code null} and must not contain {@code null} elements
     * @return {@code Ok(List<V>)} if all elements are {@code Ok}, or the first {@code Err} encountered
     * @throws NullPointerException if {@code results} is {@code null} or contains a {@code null} element
     */
    static <V, E> Result<List<V>, E> sequence(Stream<Result<V, E>> results) {
        Objects.requireNonNull(results, "results");
        try (var gathered = results.gather(Gatherer.<Result<V, E>, ArrayList<V>, Result<List<V>, E>>ofSequential(
                ArrayList::new,
                (state, element, downstream) -> {
                    Objects.requireNonNull(element, "results contains null element");
                    if (element instanceof Err<V, E> err) {
                        downstream.push(Result.err(err.error()));
                        return false;
                    }
                    state.add(((Ok<V, E>) element).value());
                    return true;
                },
                (state, downstream) -> downstream.push(Result.ok(List.copyOf(state)))
        ))) {
            return gathered.findFirst().orElseThrow();
        }
    }

    /**
     * Maps each element of an iterable through {@code mapper} and collects the results into a
     * {@code Result<List<B>, E>}. Fails fast on the first {@code Err} returned by the mapper.
     *
     * @param <A>    the input element type
     * @param <B>    the mapped value type
     * @param <E>    the error type
     * @param values the iterable of input values; must not be {@code null}
     * @param mapper a function that maps each value to a {@code Result}; must not be {@code null}
     *               and must not return {@code null}
     * @return {@code Ok(List<B>)} if all mappings succeed, or the first {@code Err} produced by the mapper
     * @throws NullPointerException if {@code values} or {@code mapper} is {@code null},
     *                              or if the mapper returns {@code null}
     */
    static <A, B, E> Result<List<B>, E> traverse(Iterable<A> values, Function<? super A, Result<B, E>> mapper) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        return traverse(StreamSupport.stream(values.spliterator(), false), mapper);
    }

    /**
     * Maps each element of a stream through {@code mapper} and collects the results into a
     * {@code Result<List<B>, E>}. Fails fast on the first {@code Err} returned by the mapper;
     * the stream is closed in all cases.
     *
     * @param <A>    the input element type
     * @param <B>    the mapped value type
     * @param <E>    the error type
     * @param values the stream of input values; must not be {@code null}
     * @param mapper a function that maps each value to a {@code Result}; must not be {@code null}
     *               and must not return {@code null}
     * @return {@code Ok(List<B>)} if all mappings succeed, or the first {@code Err} produced by the mapper
     * @throws NullPointerException if {@code values} or {@code mapper} is {@code null},
     *                              or if the mapper returns {@code null}
     */
    static <A, B, E> Result<List<B>, E> traverse(Stream<A> values, Function<? super A, Result<B, E>> mapper) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        try (var gathered = values.gather(Gatherer.<A, ArrayList<B>, Result<List<B>, E>>ofSequential(
                ArrayList::new,
                (state, element, downstream) -> {
                    Result<B, E> r = Objects.requireNonNull(mapper.apply(element), "traverse mapper must not return null");
                    if (r instanceof Err<B, E> err) {
                        downstream.push(Result.err(err.error()));
                        return false;
                    }
                    state.add(((Ok<B, E>) r).value());
                    return true;
                },
                (state, downstream) -> downstream.push(Result.ok(List.copyOf(state)))
        ))) {
            return gathered.findFirst().orElseThrow();
        }
    }

    // ---------- Collectors ----------

    /**
     * Returns a {@link Collector} that accumulates a {@code Stream<Result<V, E>>} into a single
     * {@code Result<List<V>, E>}.
     *
     * <p><strong>Note:</strong> this Collector is <em>not</em> fail-fast. Because the Java
     * {@link Collector} API always feeds every stream element to the accumulator before the
     * finisher runs, <strong>all elements are always consumed</strong> from the stream regardless
     * of whether any {@code Err} is present. The finisher then scans the accumulated list and
     * returns the first {@code Err} found, or {@code Ok} with an unmodifiable list of values in
     * encounter order if none exists. For true fail-fast / short-circuit behaviour use
     * {@link #sequence(Stream)} instead.
     *
     * <p>Example:
     * <pre>{@code
     * Result<List<Integer>, String> r =
     *     Stream.of(Result.ok(1), Result.ok(2), Result.ok(3))
     *           .collect(Result.toList());
     * }</pre>
     *
     * @param <V> the value type
     * @param <E> the error type
     * @return a collector that consumes all stream elements and produces {@code Ok(List<V>)} if
     *         every element is {@code Ok}, or the first {@code Err} found in encounter order
     * @throws NullPointerException if the stream contains a {@code null} element
     */
    static <V, E> Collector<Result<V, E>, ?, Result<List<V>, E>> toList() {
        return Collector.of(
            () -> new ArrayList<Result<V, E>>(),
            List::add,
            (a, b) -> { a.addAll(b); return a; },
            list -> {
                List<V> values = new ArrayList<>(list.size());
                for (Result<V, E> r : list) {
                    if (r == null) {
                        throw new NullPointerException("toList stream contains a null element");
                    }
                    if (r instanceof Err<V, E> err) {
                        return Result.err(err.error());
                    }
                    values.add(((Ok<V, E>) r).value());
                }
                return Result.ok(Collections.unmodifiableList(values));
            }
        );
    }

    /**
     * Returns a {@link Collector} that partitions a {@code Stream<Result<V, E>>} into two typed
     * lists: {@link Partition#oks()} for values from {@code Ok} elements, and
     * {@link Partition#errors()} for errors from {@code Err} elements. Both lists are unmodifiable
     * and maintain encounter order.
     *
     * <p>Example:
     * <pre>{@code
     * Result.Partition<Integer, String> p =
     *     Stream.of(Result.ok(1), Result.err("bad"), Result.ok(3))
     *           .collect(Result.partitioningBy());
     * // p.oks()    == [1, 3]
     * // p.errors() == ["bad"]
     * }</pre>
     *
     * @param <V> the value type of the {@code Ok} elements
     * @param <E> the error type of the {@code Err} elements
     * @return a collector producing a {@link Partition} of ok-values and errors
     * @throws NullPointerException if the stream contains a {@code null} element
     */
    static <V, E> Collector<Result<V, E>, ?, Partition<V, E>> partitioningBy() {
        class Acc {
            final ArrayList<V> oks = new ArrayList<>();
            final ArrayList<E> errors = new ArrayList<>();
        }
        return Collector.of(
            Acc::new,
            (acc, r) -> {
                if (r == null) {
                    throw new NullPointerException("partitioningBy stream contains a null element");
                }
                if (r instanceof Ok<V, E> ok) {
                    acc.oks.add(ok.value());
                } else {
                    acc.errors.add(((Err<V, E>) r).error());
                }
            },
            (a, b) -> { a.oks.addAll(b.oks); a.errors.addAll(b.errors); return a; },
            acc -> new Partition<>(acc.oks, acc.errors)
        );
    }

    // ---------- groupingBy ----------

    /**
     * Returns a {@link Collector} that groups stream elements by a key derived from each element.
     * Each group is collected into a {@link NonEmptyList}, making the non-emptiness of every
     * group explicit in the type. A group that appears in the returned map always contains at least
     * one element by construction — {@link NonEmptyList} encodes this invariant at the type level,
     * eliminating the need for defensive {@code isEmpty()} checks.
     *
     * <p>The returned map preserves encounter order (backed by {@link java.util.LinkedHashMap}) and
     * is unmodifiable. The rationale for using {@code NonEmptyList} instead of {@code List} is
     * documented in
     * <a href="https://domix.github.io/dmx-fun/adr/adr-017-groupingby-nonemptylist/">
     * ADR-017 — Result.groupingBy returns Map&lt;K, NonEmptyList&lt;V&gt;&gt; instead of Map&lt;K, List&lt;V&gt;&gt;</a>.
     *
     * <p>Example:
     * <pre>{@code
     * Map<String, NonEmptyList<String>> byFirstChar =
     *     Stream.of("apple", "avocado", "banana")
     *           .collect(Result.groupingBy(s -> s.substring(0, 1)));
     * // {"a" -> ["apple", "avocado"], "b" -> ["banana"]}
     * }</pre>
     *
     * @param <V>        the element type
     * @param <K>        the key type produced by the classifier
     * @param classifier function mapping each element to its group key; must not be {@code null}
     *                   and must not return {@code null}
     * @return an unmodifiable {@code Map<K, NonEmptyList<V>>} preserving encounter order
     * @throws NullPointerException if {@code classifier} is {@code null}, if a stream element is
     *                              {@code null}, or if the classifier returns {@code null}
     */
    static <V, K> Collector<V, ?, Map<K, NonEmptyList<V>>> groupingBy(
            Function<? super V, ? extends K> classifier) {
        Objects.requireNonNull(classifier, "classifier");
        return groupingByCollector(classifier,
            vs -> NonEmptyList.of(vs.get(0), vs.subList(1, vs.size())));
    }

    /**
     * Returns a {@link Collector} that groups stream elements by a key derived from each element
     * and applies a downstream function to each group's {@link NonEmptyList}.
     *
     * <p>Example:
     * <pre>{@code
     * Map<String, Long> countByFirstChar =
     *     Stream.of("apple", "avocado", "banana")
     *           .collect(Result.groupingBy(s -> s.substring(0, 1), NonEmptyList::size));
     * // {"a" -> 2, "b" -> 1}
     * }</pre>
     *
     * @param <V>        the element type
     * @param <K>        the key type produced by the classifier
     * @param <R>        the result type produced by the downstream function
     * @param classifier function mapping each element to its group key; must not be {@code null}
     *                   and must not return {@code null}
     * @param downstream function applied to each group's {@code NonEmptyList}; must not be
     *                   {@code null} and must not return {@code null}
     * @return an unmodifiable {@code Map<K, R>} preserving encounter order
     * @throws NullPointerException if {@code classifier} or {@code downstream} is {@code null},
     *                              if a stream element is {@code null}, or if the classifier or
     *                              downstream returns {@code null}
     */
    static <V, K, R> Collector<V, ?, Map<K, R>> groupingBy(
            Function<? super V, ? extends K> classifier,
            Function<? super NonEmptyList<V>, ? extends R> downstream) {
        Objects.requireNonNull(classifier, "classifier");
        Objects.requireNonNull(downstream, "downstream");
        return groupingByCollector(classifier,
            vs -> Objects.requireNonNull(
                downstream.apply(NonEmptyList.of(vs.get(0), vs.subList(1, vs.size()))),
                "downstream must not return null"));
    }

    /**
     * Shared accumulation logic for both {@link #groupingBy} overloads.
     * Builds a {@code LinkedHashMap<K, ArrayList<V>>} and applies {@code groupFinisher}
     * to each group's list in the finisher step.
     */
    private static <V, K, R> Collector<V, ?, Map<K, R>> groupingByCollector(
            Function<? super V, ? extends K> classifier,
            Function<ArrayList<V>, ? extends R> groupFinisher) {
        class Acc { final Map<K, ArrayList<V>> map = new LinkedHashMap<>(); }
        return Collector.of(
            Acc::new,
            (acc, v) -> {
                Objects.requireNonNull(v, "groupingBy stream element must not be null");
                K key = Objects.requireNonNull(classifier.apply(v), "classifier must not return null");
                acc.map.computeIfAbsent(key, k -> new ArrayList<>()).add(v);
            },
            (a, b) -> {
                b.map.forEach((k, vs) -> a.map.computeIfAbsent(k, __ -> new ArrayList<>()).addAll(vs));
                return a;
            },
            acc -> {
                Map<K, R> result = new LinkedHashMap<>();
                acc.map.forEach((k, vs) -> result.put(k, groupFinisher.apply(vs)));
                return Collections.unmodifiableMap(result);
            }
        );
    }

    // ---------- zip / zip3 ----------

    /**
     * Combines two {@code Result} values into a single {@code Result} containing a {@link Tuple2}.
     * Fail-fast: returns the first {@code Err} encountered.
     *
     * @param <V1> value type of the first result
     * @param <V2> value type of the second result
     * @param <E>  shared error type
     * @param r1   first result; must not be {@code null}
     * @param r2   second result; must not be {@code null}
     * @return {@code Ok(Tuple2(v1, v2))} if both are {@code Ok}, otherwise the first {@code Err}
     * @throws NullPointerException if {@code r1} or {@code r2} is {@code null}
     */
    static <V1, V2, E> Result<Tuple2<V1, V2>, E> zip(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2) {
        Objects.requireNonNull(r1, "r1");
        Objects.requireNonNull(r2, "r2");
        return switch (r1) {
            case Err<?, ? extends E> e -> Result.err(e.error());
            case Ok<? extends V1, ?> ok1 -> switch (r2) {
                case Err<?, ? extends E> e -> Result.err(e.error());
                case Ok<? extends V2, ?> ok2 -> Result.ok(new Tuple2<>(ok1.value(), ok2.value()));
            };
        };
    }

    /**
     * Combines three {@code Result} values into a single {@code Result} containing a {@link Tuple3}.
     * Fail-fast: returns the first {@code Err} encountered.
     *
     * @param <V1> value type of the first result
     * @param <V2> value type of the second result
     * @param <V3> value type of the third result
     * @param <E>  shared error type
     * @param r1   first result; must not be {@code null}
     * @param r2   second result; must not be {@code null}
     * @param r3   third result; must not be {@code null}
     * @return {@code Ok(Tuple3(v1, v2, v3))} if all three are {@code Ok}, otherwise the first {@code Err}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, E> Result<Tuple3<V1, V2, V3>, E> zip3(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2,
            Result<? extends V3, ? extends E> r3) {
        Objects.requireNonNull(r1, "r1");
        Objects.requireNonNull(r2, "r2");
        Objects.requireNonNull(r3, "r3");
        return switch (r1) {
            case Err<?, ? extends E> e -> Result.err(e.error());
            case Ok<? extends V1, ?> ok1 -> switch (r2) {
                case Err<?, ? extends E> e -> Result.err(e.error());
                case Ok<? extends V2, ?> ok2 -> switch (r3) {
                    case Err<?, ? extends E> e -> Result.err(e.error());
                    case Ok<? extends V3, ?> ok3 -> Result.ok(new Tuple3<>(ok1.value(), ok2.value(), ok3.value()));
                };
            };
        };
    }

    /**
     * Combines three {@code Result} values using a {@link TriFunction}.
     * Fail-fast: returns the first {@code Err} encountered.
     *
     * @param <V1>     value type of the first result
     * @param <V2>     value type of the second result
     * @param <V3>     value type of the third result
     * @param <R>      result value type
     * @param <E>      shared error type
     * @param r1       first result; must not be {@code null}
     * @param r2       second result; must not be {@code null}
     * @param r3       third result; must not be {@code null}
     * @param combiner function applied to the three values; must not be {@code null}
     * @return {@code Ok(combiner(v1, v2, v3))} if all three are {@code Ok}, otherwise the first {@code Err}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, R, E> Result<R, E> zipWith3(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2,
            Result<? extends V3, ? extends E> r3,
            TriFunction<? super V1, ? super V2, ? super V3, ? extends R> combiner) {
        Objects.requireNonNull(r1, "r1");
        Objects.requireNonNull(r2, "r2");
        Objects.requireNonNull(r3, "r3");
        Objects.requireNonNull(combiner, "combiner");
        return switch (r1) {
            case Err<?, ? extends E> e -> Result.err(e.error());
            case Ok<? extends V1, ?> ok1 -> switch (r2) {
                case Err<?, ? extends E> e -> Result.err(e.error());
                case Ok<? extends V2, ?> ok2 -> switch (r3) {
                    case Err<?, ? extends E> e -> Result.err(e.error());
                    case Ok<? extends V3, ?> ok3 -> Result.ok(Objects.requireNonNull(
                        combiner.apply(ok1.value(), ok2.value(), ok3.value()), "combiner returned null"));
                };
            };
        };
    }

    // ---------- zipWith / map2 / map3 ----------

    /**
     * Combines the value of this {@code Result} with the value of {@code other}.
     * Fail-fast: returns the first {@code Err} encountered, this {@code Result} before
     * {@code other}.
     *
     * @param <B>      value type of {@code other}
     * @param <R>      result value type
     * @param other    the {@code Result} to combine with; must not be {@code null}
     * @param combiner function applied to both values; must not be {@code null}
     *                 and must not return {@code null}
     * @return {@code Ok(combiner(value, b))} if both are {@code Ok}, otherwise the first
     *         {@code Err}
     * @throws NullPointerException if {@code other} or {@code combiner} is {@code null}
     */
    default <B, R> Result<R, Error> zipWith(
            Result<? extends B, ? extends Error> other,
            BiFunction<? super Value, ? super B, ? extends R> combiner) {
        Objects.requireNonNull(other, "other");
        Objects.requireNonNull(combiner, "combiner");
        return map2(this, other, combiner);
    }

    /**
     * Combines two {@code Result} values using a {@link BiFunction}.
     * Fail-fast: returns the first {@code Err} encountered.
     *
     * @param <V1>     value type of the first result
     * @param <V2>     value type of the second result
     * @param <R>      result value type
     * @param <E>      shared error type
     * @param r1       first result; must not be {@code null}
     * @param r2       second result; must not be {@code null}
     * @param combiner function applied to both values; must not be {@code null}
     *                 and must not return {@code null}
     * @return {@code Ok(combiner(v1, v2))} if both are {@code Ok}, otherwise the first
     *         {@code Err}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, R, E> Result<R, E> map2(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2,
            BiFunction<? super V1, ? super V2, ? extends R> combiner) {
        Objects.requireNonNull(r1, "r1");
        Objects.requireNonNull(r2, "r2");
        Objects.requireNonNull(combiner, "combiner");
        return switch (r1) {
            case Err<?, ? extends E> e -> Result.err(e.error());
            case Ok<? extends V1, ?> ok1 -> switch (r2) {
                case Err<?, ? extends E> e -> Result.err(e.error());
                case Ok<? extends V2, ?> ok2 -> Result.ok(Objects.requireNonNull(
                    combiner.apply(ok1.value(), ok2.value()), "combiner returned null"));
            };
        };
    }

    /**
     * Alias for {@link #zipWith3}, with the name that {@link Option#map3} uses.
     *
     * @param <V1>     value type of the first result
     * @param <V2>     value type of the second result
     * @param <V3>     value type of the third result
     * @param <R>      result value type
     * @param <E>      shared error type
     * @param r1       first result; must not be {@code null}
     * @param r2       second result; must not be {@code null}
     * @param r3       third result; must not be {@code null}
     * @param combiner function applied to the three values; must not be {@code null}
     *                 and must not return {@code null}
     * @return {@code Ok(combiner(v1, v2, v3))} if all three are {@code Ok}, otherwise the
     *         first {@code Err}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, R, E> Result<R, E> map3(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2,
            Result<? extends V3, ? extends E> r3,
            TriFunction<? super V1, ? super V2, ? super V3, ? extends R> combiner) {
        return zipWith3(r1, r2, r3, combiner);
    }

    // ---------- zip4 ----------

    /**
     * Combines four {@code Result} values into a single {@code Result} containing a {@link Tuple4}.
     * Fail-fast: returns the first {@code Err} encountered.
     *
     * @param <V1> value type of the first result
     * @param <V2> value type of the second result
     * @param <V3> value type of the third result
     * @param <V4> value type of the fourth result
     * @param <E>  shared error type
     * @param r1   first result; must not be {@code null}
     * @param r2   second result; must not be {@code null}
     * @param r3   third result; must not be {@code null}
     * @param r4   fourth result; must not be {@code null}
     * @return {@code Ok(Tuple4(v1,v2,v3,v4))} if all four are {@code Ok}, otherwise the first {@code Err}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, V4, E> Result<Tuple4<V1, V2, V3, V4>, E> zip4(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2,
            Result<? extends V3, ? extends E> r3,
            Result<? extends V4, ? extends E> r4) {
        Objects.requireNonNull(r1, "r1");
        Objects.requireNonNull(r2, "r2");
        Objects.requireNonNull(r3, "r3");
        Objects.requireNonNull(r4, "r4");
        return switch (r1) {
            case Err<?, ? extends E> e -> Result.err(e.error());
            case Ok<? extends V1, ?> ok1 -> switch (r2) {
                case Err<?, ? extends E> e -> Result.err(e.error());
                case Ok<? extends V2, ?> ok2 -> switch (r3) {
                    case Err<?, ? extends E> e -> Result.err(e.error());
                    case Ok<? extends V3, ?> ok3 -> switch (r4) {
                        case Err<?, ? extends E> e -> Result.err(e.error());
                        case Ok<? extends V4, ?> ok4 -> Result.ok(new Tuple4<>(ok1.value(), ok2.value(), ok3.value(), ok4.value()));
                    };
                };
            };
        };
    }

    /**
     * Combines four {@code Result} values using a {@link QuadFunction}.
     * Fail-fast: returns the first {@code Err} encountered.
     *
     * @param <V1>     value type of the first result
     * @param <V2>     value type of the second result
     * @param <V3>     value type of the third result
     * @param <V4>     value type of the fourth result
     * @param <R>      result value type
     * @param <E>      shared error type
     * @param r1       first result; must not be {@code null}
     * @param r2       second result; must not be {@code null}
     * @param r3       third result; must not be {@code null}
     * @param r4       fourth result; must not be {@code null}
     * @param combiner function applied to the four values; must not be {@code null}
     * @return {@code Ok(combiner(v1,v2,v3,v4))} if all four are {@code Ok}, otherwise the first {@code Err}
     * @throws NullPointerException if any argument is {@code null}
     */
    static <V1, V2, V3, V4, R, E> Result<R, E> zipWith4(
            Result<? extends V1, ? extends E> r1,
            Result<? extends V2, ? extends E> r2,
            Result<? extends V3, ? extends E> r3,
            Result<? extends V4, ? extends E> r4,
            QuadFunction<? super V1, ? super V2, ? super V3, ? super V4, ? extends R> combiner) {
        Objects.requireNonNull(r1, "r1");
        Objects.requireNonNull(r2, "r2");
        Objects.requireNonNull(r3, "r3");
        Objects.requireNonNull(r4, "r4");
        Objects.requireNonNull(combiner, "combiner");
        return switch (r1) {
            case Err<?, ? extends E> e -> Result.err(e.error());
            case Ok<? extends V1, ?> ok1 -> switch (r2) {
                case Err<?, ? extends E> e -> Result.err(e.error());
                case Ok<? extends V2, ?> ok2 -> switch (r3) {
                    case Err<?, ? extends E> e -> Result.err(e.error());
                    case Ok<? extends V3, ?> ok3 -> switch (r4) {
                        case Err<?, ? extends E> e -> Result.err(e.error());
                        case Ok<? extends V4, ?> ok4 -> Result.ok(Objects.requireNonNull(
                            combiner.apply(ok1.value(), ok2.value(), ok3.value(), ok4.value()),
                            "combiner returned null"));
                    };
                };
            };
        };
    }

}
