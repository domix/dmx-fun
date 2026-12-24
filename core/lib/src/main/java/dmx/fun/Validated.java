package dmx.fun;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collector;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * A sealed interface representing a validated value that can either be a successful value
 * ({@link Validated.Valid}) or an error ({@link Validated.Invalid}).
 *
 * <p>Unlike {@link Result}, which stops at the first error (fail-fast), {@code Validated} supports
 * applicative-style <em>error accumulation</em> via {@link #combine} and {@link #product}.
 * This makes it ideal for form/DTO validation where all errors should be reported at once.
 * Sequential fail-fast composition is still available through {@link #flatMap}.
 *
 * <p>The deliberate co-existence of both types — {@code Validated} for accumulation and
 * {@link Result} for fail-fast — is documented in
 * <a href="https://domix.github.io/dmx-fun/adr/adr-006-validated-vs-result/">
 * ADR-006 — Validated (error accumulation) vs Result (fail-fast)</a>.
 *
 * <p>This interface is {@link NullMarked}: all types are non-null by default.
 *
 * @param <E> the type of the error contained in an invalid result
 * @param <A> the type of the value contained in a valid result
 */
@NullMarked
public sealed interface Validated<E, A> extends Bicontainer<A, E> permits Validated.Valid, Validated.Invalid {

    /**
     * Represents a valid result containing a value of type {@code A}.
     *
     * @param <E>   the type of the error (unused here)
     * @param <A>   the type of the value
     * @param value the non-null value; passing {@code null} throws {@link NullPointerException}
     */
    record Valid<E, A>(A value) implements Validated<E, A> {
        /** Compact canonical constructor — validates that {@code value} is non-null. */
        public Valid {
            Objects.requireNonNull(value, "Valid value must not be null");
        }
    }

    /**
     * Represents an invalid result containing an error of type {@code E}.
     *
     * @param <E>   the type of the error
     * @param <A>   the type of the value (unused here)
     * @param error the non-null error; passing {@code null} throws {@link NullPointerException}
     */
    record Invalid<E, A>(E error) implements Validated<E, A> {
        /** Compact canonical constructor — validates that {@code error} is non-null. */
        public Invalid {
            Objects.requireNonNull(error, "Invalid error must not be null");
        }
    }

    // ---------- Factories ----------

    /**
     * Creates a {@link Valid} instance wrapping the given value.
     *
     * @param <E>   the error type
     * @param <A>   the value type
     * @param value the non-null value
     * @return a {@code Validated} in the valid state
     * @throws NullPointerException if {@code value} is {@code null}
     */
    static <E, A> Validated<E, A> valid(A value) {
        return new Valid<>(value);
    }

    /**
     * Creates an {@link Invalid} instance wrapping the given error.
     *
     * @param <E>   the error type
     * @param <A>   the value type
     * @param error the non-null error
     * @return a {@code Validated} in the invalid state
     * @throws NullPointerException if {@code error} is {@code null}
     */
    static <E, A> Validated<E, A> invalid(E error) {
        return new Invalid<>(error);
    }

    // ---------- Predicates ----------

    /** Returns {@code true} if this instance is the success ({@link Valid}) variant. */
    @Override
    default boolean isSuccess() {
        return this instanceof Valid<?, ?>;
    }

    /**
     * Returns {@code true} if this instance is {@link Valid}.
     *
     * @return {@code true} for {@code Valid}, {@code false} for {@code Invalid}
     */
    default boolean isValid() {
        return isSuccess();
    }

    /**
     * Returns {@code true} if this instance is {@link Invalid}.
     *
     * @return {@code true} for {@code Invalid}, {@code false} for {@code Valid}
     */
    default boolean isInvalid() {
        return !isSuccess();
    }

    // ---------- Accessors ----------

    /**
     * Retrieves the value if this is {@link Valid}.
     *
     * @return the contained value
     * @throws NoSuchElementException if this is {@link Invalid}
     */
    default A get() {
        return switch (this) {
            case Valid<E, A> v -> v.value();
            case Invalid<E, A> _ -> throw new NoSuchElementException("No value present. This Validated is Invalid.");
        };
    }

    /**
     * Retrieves the error if this is {@link Invalid}.
     *
     * @return the contained error
     * @throws NoSuchElementException if this is {@link Valid}
     */
    default E getError() {
        return switch (this) {
            case Invalid<E, A> inv -> inv.error();
            case Valid<E, A> _ -> throw new NoSuchElementException("No error present. This Validated is Valid.");
        };
    }

    /**
     * Returns the success value if present, or {@code null} otherwise.
     *
     * <p>Declared here, and not only in the package-private parent interface, so that libraries
     * that look up getters by reflection find a public method.
     *
     * @return the success value, or {@code null} if this is {@code Invalid}
     */
    @Override
    default @Nullable A getOrNull() {
        return Bicontainer.super.getOrNull();
    }

    // ---------- Transformations ----------

    /**
     * Transforms the value with {@code mapper} if {@link Valid}; leaves {@link Invalid} unchanged.
     *
     * @param <B>    the new value type
     * @param mapper the mapping function
     * @return a new {@code Validated} with the mapped value, or the original error
     */
    default <B> Validated<E, B> map(Function<? super A, ? extends B> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Valid<E, A> v -> Validated.valid(Objects.requireNonNull(mapper.apply(v.value()), "map mapper returned null"));
            case Invalid<E, A> inv -> Validated.invalid(inv.error());
        };
    }

    /**
     * Transforms the error with {@code mapper} if {@link Invalid}; leaves {@link Valid} unchanged.
     *
     * @param <F>    the new error type
     * @param mapper the error mapping function
     * @return a new {@code Validated} with the mapped error, or the original value
     */
    default <F> Validated<F, A> mapError(Function<? super E, ? extends F> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Valid<E, A> v -> Validated.valid(v.value());
            case Invalid<E, A> inv -> Validated.invalid(Objects.requireNonNull(mapper.apply(inv.error()), "mapError mapper returned null"));
        };
    }

    /**
     * Fail-fast sequential composition: applies {@code mapper} to the value if {@link Valid}.
     * If this is {@link Invalid}, the error is propagated without calling {@code mapper}.
     *
     * @param <B>    the new value type
     * @param mapper a function that maps the value to a new {@code Validated}
     * @return the result of {@code mapper} if valid, otherwise this invalid
     */
    default <B> Validated<E, B> flatMap(Function<? super A, Validated<E, B>> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Valid<E, A> v -> Objects.requireNonNull(mapper.apply(v.value()), "flatMap mapper must not return null");
            case Invalid<E, A> inv -> Validated.invalid(inv.error());
        };
    }

    // ---------- Error-accumulating combination ----------

    /**
     * Combines this {@code Validated} with {@code other}, accumulating errors when both are invalid.
     *
     * <table>
     *   <caption>Combination semantics</caption>
     *   <tr><th>this</th><th>other</th><th>result</th></tr>
     *   <tr><td>Valid</td><td>Valid</td><td>Valid(Tuple2(a, b))</td></tr>
     *   <tr><td>Valid</td><td>Invalid</td><td>Invalid(other.error)</td></tr>
     *   <tr><td>Invalid</td><td>Valid</td><td>Invalid(this.error)</td></tr>
     *   <tr><td>Invalid</td><td>Invalid</td><td>Invalid(errMerge(this.error, other.error))</td></tr>
     * </table>
     *
     * @param <B>      the value type of the other {@code Validated}
     * @param other    the other {@code Validated} to combine with
     * @param errMerge a function to merge two errors when both are invalid
     * @return a {@code Validated} containing a {@link Tuple2} of values, or an accumulated error
     */
    default <B> Validated<E, Tuple2<A, B>> product(Validated<E, B> other, BinaryOperator<E> errMerge) {
        Objects.requireNonNull(other, "other");
        Objects.requireNonNull(errMerge, "errMerge");
        record Pair<X, Y>(X left, Y right) {}
        return switch (new Pair<>(this, other)) {
            case Pair(Valid<E, A> v,     Valid<E, B>   ob) -> Validated.valid(new Tuple2<>(v.value(), ob.value()));
            case Pair(Valid<E, A> _,     Invalid<E, B> oi) -> Validated.invalid(oi.error());
            case Pair(Invalid<E, A> inv, Valid<E, B>   _ ) -> Validated.invalid(inv.error());
            case Pair(Invalid<E, A> inv, Invalid<E, B> oi) -> Validated.invalid(
                Objects.requireNonNull(errMerge.apply(inv.error(), oi.error()), "errMerge returned null")
            );
        };
    }

    /**
     * Combines this {@code Validated} with {@code other}, accumulating errors and merging values.
     * Implemented as {@code product(other, errMerge).map(t -> valueMerge.apply(t._1(), t._2()))}.
     *
     * @param <B>        the value type of the other {@code Validated}
     * @param <C>        the result value type
     * @param other      the other {@code Validated} to combine with
     * @param errMerge   a function to merge two errors when both are invalid
     * @param valueMerge a function to merge two values when both are valid
     * @return a {@code Validated} with the merged value, or an accumulated error
     */
    default <B, C> Validated<E, C> combine(
        Validated<E, B> other,
        BinaryOperator<E> errMerge,
        BiFunction<? super A, ? super B, ? extends C> valueMerge
    ) {
        Objects.requireNonNull(valueMerge, "valueMerge");
        return product(other, errMerge).map(t -> valueMerge.apply(t._1(), t._2()));
    }

    // ---------- Side effects ----------

    /**
     * Executes {@code action} with the value if {@link Valid}; returns {@code this} unchanged.
     *
     * @param action a consumer of the value
     * @return this instance
     */
    default Validated<E, A> peek(Consumer<? super A> action) {
        Objects.requireNonNull(action, "action");
        if (this instanceof Valid<E, A>(A value)) {
            action.accept(value);
        }
        return this;
    }

    /**
     * Executes {@code action} with the error if {@link Invalid}; returns {@code this} unchanged.
     *
     * @param action a consumer of the error
     * @return this instance
     */
    default Validated<E, A> peekError(Consumer<? super E> action) {
        Objects.requireNonNull(action, "action");
        if (this instanceof Invalid<E, A>(E error)) {
            action.accept(error);
        }
        return this;
    }

    // ---------- Recovery and fallback ----------

    /**
     * Turns an {@link Invalid} into a {@link Valid} by applying {@code rescue} to the error.
     * A {@link Valid} is returned unchanged.
     *
     * @param rescue maps the error to a value; must not be {@code null} and must not return
     *               {@code null}
     * @return this instance if valid, otherwise a {@code Valid} with the recovered value
     * @throws NullPointerException if {@code rescue} is {@code null} or returns {@code null}
     */
    default Validated<E, A> recover(Function<? super E, ? extends A> rescue) {
        Objects.requireNonNull(rescue, "rescue");
        return switch (this) {
            case Valid<E, A> _ -> this;
            case Invalid<E, A> inv -> Validated.valid(
                Objects.requireNonNull(rescue.apply(inv.error()), "rescue returned null"));
        };
    }

    /**
     * Replaces an {@link Invalid} with the result of applying {@code rescue} to the error, which
     * may be invalid again. A {@link Valid} is returned unchanged.
     *
     * <p>The original error is not accumulated: when {@code rescue} returns an {@code Invalid},
     * only its error remains.
     *
     * @param rescue maps the error to a new {@code Validated}; must not be {@code null} and must
     *               not return {@code null}
     * @return this instance if valid, otherwise the result of {@code rescue}
     * @throws NullPointerException if {@code rescue} is {@code null} or returns {@code null}
     */
    default Validated<E, A> recoverWith(Function<? super E, Validated<E, A>> rescue) {
        Objects.requireNonNull(rescue, "rescue");
        return switch (this) {
            case Valid<E, A> _ -> this;
            case Invalid<E, A> inv -> Objects.requireNonNull(rescue.apply(inv.error()), "rescue returned null");
        };
    }

    /**
     * Returns this instance if {@link Valid}, otherwise {@code alternative}. The errors of both
     * are not accumulated; use {@link #combine} for that.
     *
     * @param alternative the fallback; must not be {@code null}
     * @return this instance if valid, otherwise {@code alternative}
     * @throws NullPointerException if {@code alternative} is {@code null}
     */
    default Validated<E, A> orElse(Validated<E, A> alternative) {
        Objects.requireNonNull(alternative, "alternative");
        return isValid() ? this : alternative;
    }

    /**
     * Returns this instance if {@link Valid}, otherwise the result of {@code alternative}, which
     * is called only in that case.
     *
     * @param alternative supplies the fallback; must not be {@code null} and must not return
     *                    {@code null}
     * @return this instance if valid, otherwise the supplied {@code Validated}
     * @throws NullPointerException if {@code alternative} is {@code null}, or is called and
     *                              returns {@code null}
     */
    default Validated<E, A> orElse(Supplier<Validated<E, A>> alternative) {
        Objects.requireNonNull(alternative, "alternative");
        return isValid() ? this : Objects.requireNonNull(alternative.get(), "alternative returned null");
    }

    // ---------- Interop ----------

    /**
     * Converts this {@code Validated} to a {@link Result}.
     * {@link Valid} maps to {@link Result.Ok}; {@link Invalid} maps to {@link Result.Err}.
     *
     * @return a {@code Result} equivalent of this {@code Validated}
     */
    default Result<A, E> toResult() {
        return switch (this) {
            case Valid<E, A> v -> Result.ok(v.value());
            case Invalid<E, A> inv -> Result.err(inv.error());
        };
    }

    /**
     * Converts this {@code Validated} to a {@link Try}.
     * {@link Valid} maps to {@link Try#success}; {@link Invalid} maps to {@link Try#failure}
     * using the provided error mapper.
     *
     * @param errorMapper maps the error to a {@link Throwable}
     * @return a {@code Try} equivalent of this {@code Validated}
     * @throws NullPointerException if {@code errorMapper} is null or returns null
     */
    default Try<A> toTry(Function<E, ? extends Throwable> errorMapper) {
        Objects.requireNonNull(errorMapper, "errorMapper");
        return switch (this) {
            case Valid<E, A> v -> Try.success(v.value());
            case Invalid<E, A> inv -> Try.failure(
                Objects.requireNonNull(errorMapper.apply(inv.error()), "errorMapper returned null")
            );
        };
    }

    /**
     * Converts this {@code Validated} to an {@link Either}.
     *
     * <p>{@link Valid} maps to {@link Either#right}; {@link Invalid} maps to {@link Either#left}.
     * Useful as an escape hatch from error-accumulating validation into the short-circuiting
     * {@code Either} world, for example to apply {@code flatMap} after validation succeeds.
     *
     * @return an {@code Either<E, A>} equivalent of this {@code Validated}
     */
    default Either<E, A> toEither() {
        return switch (this) {
            case Valid<E, A> v     -> Either.right(v.value());
            case Invalid<E, A> inv -> Either.left(inv.error());
        };
    }

    /**
     * Converts this {@code Validated} to a JDK {@link Optional}.
     * {@link Valid} maps to {@link Optional#of}; {@link Invalid} maps to {@link Optional#empty()}.
     * The error is discarded on the invalid track.
     *
     * @return an {@code Optional} containing the success value, or empty
     */
    default Optional<A> toOptional() {
        return switch (this) {
            case Valid<E, A> v     -> Optional.of(v.value());
            case Invalid<E, A> _   -> Optional.empty();
        };
    }

    /**
     * Converts a {@link Result} to a {@code Validated}.
     * {@link Result.Ok} maps to {@link Valid}; {@link Result.Err} maps to {@link Invalid}.
     *
     * @param <E>    the error type
     * @param <A>    the value type
     * @param result the result to convert; must not be null
     * @return the equivalent {@code Validated}
     * @throws NullPointerException if {@code result} is null
     */
    static <E, A> Validated<E, A> fromResult(Result<A, E> result) {
        Objects.requireNonNull(result, "result");
        return switch (result) {
            case Result.Ok<A, E> ok -> Validated.valid(ok.value());
            case Result.Err<A, E> err -> Validated.invalid(err.error());
        };
    }

    /**
     * Converts an {@link Option} to a {@code Validated}.
     * {@link Option.Some} maps to {@link Valid}; {@link Option#none()} maps to {@link Invalid}
     * using the provided error.
     *
     * @param <E>         the error type
     * @param <A>         the value type
     * @param option      the option to convert; must not be null
     * @param errorIfNone the error to use if the option is empty
     * @return the equivalent {@code Validated}
     * @throws NullPointerException if {@code option} is null
     */
    static <E, A> Validated<E, A> fromOption(Option<? extends A> option, E errorIfNone) {
        Objects.requireNonNull(option, "option");
        Objects.requireNonNull(errorIfNone, "errorIfNone");
        return switch (option) {
            case Option.Some<? extends A> s -> Validated.valid(s.value());
            case Option.None<? extends A> _ -> Validated.invalid(errorIfNone);
        };
    }

    /**
     * Converts a {@link Try} to a {@code Validated}.
     * {@link Try#success} maps to {@link Valid}; {@link Try#failure} maps to {@link Invalid}
     * using the provided error mapper.
     *
     * @param <E>         the error type
     * @param <A>         the value type
     * @param t           the try to convert; must not be null
     * @param errorMapper maps the throwable to an error; must not return null
     * @return the equivalent {@code Validated}
     * @throws NullPointerException if {@code t} or {@code errorMapper} is null
     */
    static <E, A> Validated<E, A> fromTry(Try<A> t, Function<? super Throwable, E> errorMapper) {
        Objects.requireNonNull(t, "t");
        Objects.requireNonNull(errorMapper, "errorMapper");
        return switch (t) {
            case Try.Success<A> s -> Validated.valid(s.value());
            case Try.Failure<A> f -> Validated.invalid(
                Objects.requireNonNull(errorMapper.apply(f.cause()), "errorMapper returned null")
            );
        };
    }

    /**
     * Converts an {@link Either} to a {@code Validated}.
     * {@link Either#right} maps to {@link Valid}; {@link Either#left} maps to {@link Invalid}.
     *
     * @param <E>    the error type
     * @param <A>    the value type
     * @param either the either to convert; must not be null
     * @return the equivalent {@code Validated}
     * @throws NullPointerException if {@code either} is null
     */
    static <E, A> Validated<E, A> fromEither(Either<? extends E, ? extends A> either) {
        Objects.requireNonNull(either, "either");
        return switch (either) {
            case Either.Right<? extends E, ? extends A> r -> Validated.valid(r.value());
            case Either.Left<? extends E, ? extends A> l  -> Validated.invalid(l.value());
        };
    }

    /**
     * Converts a JDK {@link Optional} to a {@code Validated}.
     * {@link Optional#isPresent()} maps to {@link Valid}; {@link Optional#isEmpty()} maps to
     * {@link Invalid} using the provided error.
     *
     * @param <E>          the error type
     * @param <A>          the value type
     * @param optional     the optional to convert; must not be null
     * @param errorIfEmpty the error to use if the optional is empty; must not be null
     * @return the equivalent {@code Validated}
     * @throws NullPointerException if {@code optional} or {@code errorIfEmpty} is null
     */
    static <E, A> Validated<E, A> fromOptional(Optional<? extends A> optional, E errorIfEmpty) {
        Objects.requireNonNull(optional, "optional");
        Objects.requireNonNull(errorIfEmpty, "errorIfEmpty");
        return optional.isPresent()
            ? Validated.valid(optional.get())
            : Validated.invalid(errorIfEmpty);
    }

    // ---------- sequence / traverse ----------

    /**
     * Transforms an iterable of {@code Validated<E, A>} into a single {@code Validated<E, List<A>>}.
     * All errors are accumulated using {@code errMerge}; all valid values are collected in order.
     * If any element is {@link Invalid}, no values are collected and the accumulated error is returned.
     *
     * @param <E>       the error type
     * @param <A>       the value type
     * @param validated the iterable of validated values; must not be null or contain null elements
     * @param errMerge  a function to merge two errors; used when multiple elements are invalid
     * @return {@code Valid(List<A>)} if all elements are valid, or {@code Invalid(accumulatedError)}
     * @throws NullPointerException if {@code validated} or {@code errMerge} is null,
     *                              or if {@code validated} contains a null element
     */
    static <E, A> Validated<E, List<A>> sequence(
        Iterable<Validated<E, A>> validated,
        BinaryOperator<E> errMerge
    ) {
        Objects.requireNonNull(validated, "validated");
        Objects.requireNonNull(errMerge, "errMerge");
        return accumulate(validated, errMerge);
    }

    /**
     * Transforms a stream of {@code Validated<E, A>} into a single {@code Validated<E, List<A>>}.
     * All errors are accumulated using {@code errMerge}; all valid values are collected in order.
     *
     * @param <E>       the error type
     * @param <A>       the value type
     * @param validated the stream of validated values; must not be null or contain null elements
     * @param errMerge  a function to merge two errors
     * @return {@code Valid(List<A>)} if all elements are valid, or {@code Invalid(accumulatedError)}
     * @throws NullPointerException if {@code validated} or {@code errMerge} is null,
     *                              or if the stream contains a null element
     */
    static <E, A> Validated<E, List<A>> sequence(
        Stream<Validated<E, A>> validated,
        BinaryOperator<E> errMerge
    ) {
        Objects.requireNonNull(validated, "validated");
        Objects.requireNonNull(errMerge, "errMerge");
        try (validated) {
            return accumulate((Iterable<Validated<E, A>>) validated::iterator, errMerge);
        }
    }

    /**
     * Maps each element of an iterable through {@code mapper} and collects the results into a
     * {@code Validated<E, List<B>>}, accumulating all errors.
     *
     * @param <E>      the error type
     * @param <A>      the input element type
     * @param <B>      the mapped value type
     * @param values   the iterable of input values; must not be null
     * @param mapper   a function that maps each value to a {@code Validated}; must not return null
     * @param errMerge a function to merge two errors
     * @return {@code Valid(List<B>)} if all mappings succeed, or {@code Invalid(accumulatedError)}
     * @throws NullPointerException if any argument is null or if the mapper returns null
     */
    static <E, A, B> Validated<E, List<B>> traverse(
        Iterable<A> values,
        Function<? super A, Validated<E, B>> mapper,
        BinaryOperator<E> errMerge
    ) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        Objects.requireNonNull(errMerge, "errMerge");
        Iterable<Validated<E, B>> mapped = () ->
            StreamSupport.stream(values.spliterator(), false)
                .map(a -> Objects.requireNonNull(mapper.apply(a), "traverse mapper must not return null"))
                .iterator();
        return accumulate(mapped, errMerge);
    }

    // ---------- collector / traverseCollector ----------

    /**
     * Returns a {@link Collector} that accumulates a stream of {@code Validated<E, A>} into a
     * single {@code Validated<E, List<A>>}, collecting all valid values and merging all errors
     * left-to-right using {@code errMerge}.
     *
     * <p>Compatible with parallel streams: partial results from each split are combined via
     * {@code errMerge} on errors and list concatenation on values.
     *
     * @param <E>      the error type
     * @param <A>      the value type
     * @param errMerge a function to merge two errors; must not return {@code null}
     * @return a {@code Collector} producing {@code Valid(List<A>)} if all elements are valid,
     *         or {@code Invalid(accumulatedError)} otherwise
     * @throws NullPointerException if {@code errMerge} is null
     */
    static <E, A> Collector<Validated<E, A>, ?, Validated<E, List<A>>> collector(
        BinaryOperator<E> errMerge
    ) {
        Objects.requireNonNull(errMerge, "errMerge");
        return Collector.of(
            () -> new ArrayList<Validated<E, A>>(),
            ArrayList::add,
            (left, right) -> { left.addAll(right); return left; },
            list -> accumulate(list, errMerge)
        );
    }

    /**
     * Returns a {@link Collector} that maps each input element through {@code mapper} and
     * accumulates the results into a single {@code Validated<E, List<B>>}, collecting all valid
     * values and merging all errors left-to-right using {@code errMerge}.
     *
     * <p>The mapper is applied eagerly during accumulation, so parallel streams benefit from
     * parallel mapping. Compatible with parallel streams.
     *
     * @param <E>      the error type
     * @param <A>      the input element type
     * @param <B>      the mapped value type
     * @param mapper   a function mapping each element to a {@code Validated}; must not return {@code null}
     * @param errMerge a function to merge two errors; must not return {@code null}
     * @return a {@code Collector} producing {@code Valid(List<B>)} if all mappings succeed,
     *         or {@code Invalid(accumulatedError)} otherwise
     * @throws NullPointerException if {@code mapper} or {@code errMerge} is null
     */
    static <E, A, B> Collector<A, ?, Validated<E, List<B>>> traverseCollector(
        Function<? super A, Validated<E, B>> mapper,
        BinaryOperator<E> errMerge
    ) {
        Objects.requireNonNull(mapper, "mapper");
        Objects.requireNonNull(errMerge, "errMerge");
        return Collector.of(
            () -> new ArrayList<Validated<E, B>>(),
            (list, a) -> list.add(Objects.requireNonNull(mapper.apply(a), "traverseCollector mapper must not return null")),
            (left, right) -> { left.addAll(right); return left; },
            list -> accumulate(list, errMerge)
        );
    }

    // ---------- NonEmptyList (NEL) convenience ----------

    /**
     * Creates an {@link Invalid} {@code Validated} whose error is a singleton
     * {@link NonEmptyList} containing {@code error}.
     *
     * <p>This is the canonical way to start error accumulation with {@code NonEmptyList} errors:
     * multiple {@code invalidNel} results can be combined with
     * {@link #combine(Validated, BinaryOperator, BiFunction)} using
     * {@link NonEmptyList#concat} as the merger, and the resulting error list is always non-empty.
     *
     * <pre>{@code
     * Validated<NonEmptyList<String>, String> v1 = Validated.invalidNel("email is required");
     * Validated<NonEmptyList<String>, String> v2 = Validated.invalidNel("name is required");
     * Validated<NonEmptyList<String>, Form> combined =
     *     v1.combine(v2, NonEmptyList::concat, (e, n) -> new Form(e, n));
     * // combined.getError() → NonEmptyList["email is required", "name is required"]
     * }</pre>
     *
     * @param <E>   the error element type
     * @param <A>   the value type
     * @param error the single error to wrap; must not be {@code null}
     * @return an {@code Invalid<NonEmptyList<E>, A>}
     * @throws NullPointerException if {@code error} is {@code null}
     */
    static <E, A> Validated<NonEmptyList<E>, A> invalidNel(E error) {
        Objects.requireNonNull(error, "error");
        return Validated.invalid(NonEmptyList.singleton(error));
    }

    /**
     * Sequences an {@link Iterable} of {@code Validated<NonEmptyList<E>, A>} into a single
     * {@code Validated<NonEmptyList<E>, List<A>>}, accumulating all errors using
     * {@link NonEmptyList#concat}.
     *
     * <p>Convenience wrapper around {@link #sequence(Iterable, BinaryOperator)} that supplies
     * the NEL merger automatically.
     *
     * @param <E>       the error element type
     * @param <A>       the value type
     * @param validated the iterable of validated values; must not be null or contain null elements
     * @return {@code Valid(List<A>)} if all elements are valid,
     *         or {@code Invalid(NonEmptyList<E>)} with all accumulated errors
     * @throws NullPointerException if {@code validated} is null or contains a null element
     */
    static <E, A> Validated<NonEmptyList<E>, List<A>> sequenceNel(
        Iterable<Validated<NonEmptyList<E>, A>> validated
    ) {
        Objects.requireNonNull(validated, "validated");
        return Validated.sequence(validated, NonEmptyList::concat);
    }

    /**
     * Maps each element of {@code values} through {@code mapper} and accumulates the results into
     * a {@code Validated<NonEmptyList<E>, List<B>>}, accumulating all errors using
     * {@link NonEmptyList#concat}.
     *
     * <p>Convenience wrapper around {@link #traverse(Iterable, Function, BinaryOperator)} that
     * supplies the NEL merger automatically.
     *
     * @param <E>    the error element type
     * @param <A>    the input element type
     * @param <B>    the mapped value type
     * @param values the iterable of input values; must not be null
     * @param mapper a function mapping each value to a {@code Validated}; must not return null
     * @return {@code Valid(List<B>)} if all mappings succeed,
     *         or {@code Invalid(NonEmptyList<E>)} with all accumulated errors
     * @throws NullPointerException if any argument is null or if the mapper returns null
     */
    static <E, A, B> Validated<NonEmptyList<E>, List<B>> traverseNel(
        Iterable<A> values,
        Function<? super A, Validated<NonEmptyList<E>, B>> mapper
    ) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        return Validated.traverse(values, mapper, NonEmptyList::concat);
    }

    /**
     * Combines three independent {@code Validated} values, accumulating all errors.
     *
     * <p>All three inputs are always evaluated — no short-circuit. If any are {@link Invalid},
     * all errors are merged left-to-right using {@code errMerge}. If all are {@link Valid},
     * {@code valueMerge} is applied and the result is returned as {@link Valid}.
     *
     * <pre>{@code
     * Validated<NonEmptyList<String>, Form> result = Validated.combine3(
     *     validateUsername(username),
     *     validateEmail(email),
     *     validateAge(age),
     *     NonEmptyList::concat,
     *     Form::new
     * );
     * }</pre>
     *
     * @param <E>        the error type
     * @param <A>        the value type of the first {@code Validated}
     * @param <B>        the value type of the second {@code Validated}
     * @param <C>        the value type of the third {@code Validated}
     * @param <R>        the result value type
     * @param va         the first validated value; must not be {@code null}
     * @param vb         the second validated value; must not be {@code null}
     * @param vc         the third validated value; must not be {@code null}
     * @param errMerge   a function to merge two errors when multiple inputs are invalid;
     *                   must not be {@code null} or return {@code null}
     * @param valueMerge a function to combine three values when all inputs are valid;
     *                   must not be {@code null}
     * @return {@code Valid(valueMerge(a, b, c))} if all are valid,
     *         or {@code Invalid(mergedError)} otherwise
     * @throws NullPointerException if any argument is {@code null}
     */
    static <E, A, B, C, R> Validated<E, R> combine3(
        Validated<E, A> va,
        Validated<E, B> vb,
        Validated<E, C> vc,
        BinaryOperator<E> errMerge,
        TriFunction<? super A, ? super B, ? super C, ? extends R> valueMerge
    ) {
        Objects.requireNonNull(va,         "va");
        Objects.requireNonNull(vb,         "vb");
        Objects.requireNonNull(vc,         "vc");
        Objects.requireNonNull(errMerge,   "errMerge");
        Objects.requireNonNull(valueMerge, "valueMerge");
        return va.combine(vb, errMerge, Tuple2::new)
                 .combine(vc, errMerge, (t, c) -> valueMerge.apply(t._1(), t._2(), c));
    }

    /**
     * Combines four independent {@code Validated} values, accumulating all errors.
     *
     * <p>All four inputs are always evaluated — no short-circuit. If any are {@link Invalid},
     * all errors are merged left-to-right using {@code errMerge}. If all are {@link Valid},
     * {@code valueMerge} is applied and the result is returned as {@link Valid}.
     *
     * <pre>{@code
     * Validated<NonEmptyList<String>, Form> result = Validated.combine4(
     *     validateUsername(username),
     *     validateEmail(email),
     *     validateAge(age),
     *     validateCountry(country),
     *     NonEmptyList::concat,
     *     Form::new
     * );
     * }</pre>
     *
     * @param <E>        the error type
     * @param <A>        the value type of the first {@code Validated}
     * @param <B>        the value type of the second {@code Validated}
     * @param <C>        the value type of the third {@code Validated}
     * @param <D>        the value type of the fourth {@code Validated}
     * @param <R>        the result value type
     * @param va         the first validated value; must not be {@code null}
     * @param vb         the second validated value; must not be {@code null}
     * @param vc         the third validated value; must not be {@code null}
     * @param vd         the fourth validated value; must not be {@code null}
     * @param errMerge   a function to merge two errors when multiple inputs are invalid;
     *                   must not be {@code null} or return {@code null}
     * @param valueMerge a function to combine four values when all inputs are valid;
     *                   must not be {@code null}
     * @return {@code Valid(valueMerge(a, b, c, d))} if all are valid,
     *         or {@code Invalid(mergedError)} otherwise
     * @throws NullPointerException if any argument is {@code null}
     */
    static <E, A, B, C, D, R> Validated<E, R> combine4(
        Validated<E, A> va,
        Validated<E, B> vb,
        Validated<E, C> vc,
        Validated<E, D> vd,
        BinaryOperator<E> errMerge,
        QuadFunction<? super A, ? super B, ? super C, ? super D, ? extends R> valueMerge
    ) {
        Objects.requireNonNull(va,         "va");
        Objects.requireNonNull(vb,         "vb");
        Objects.requireNonNull(vc,         "vc");
        Objects.requireNonNull(vd,         "vd");
        Objects.requireNonNull(errMerge,   "errMerge");
        Objects.requireNonNull(valueMerge, "valueMerge");
        return va.combine(vb, errMerge, Tuple2::new)
                 .combine(vc, errMerge, Tuple2::new)
                 .combine(vd, errMerge, (t, d) -> valueMerge.apply(t._1()._1(), t._1()._2(), t._2(), d));
    }

    private static <E, A> Validated<E, List<A>> accumulate(
        Iterable<Validated<E, A>> items,
        BinaryOperator<E> errMerge
    ) {
        ArrayList<A> values = new ArrayList<>();
        @Nullable E acc = null;
        for (Validated<E, A> v : items) {
            Objects.requireNonNull(v, "validated contains null element");
            switch (v) {
                case Valid<E, A> ok -> { if (acc == null) values.add(ok.value()); }
                case Invalid<E, A> err -> acc = Objects.requireNonNull(
                    (acc == null) ? err.error() : errMerge.apply(acc, err.error()),
                    "errMerge returned null");
            }
        }
        return acc != null ? Validated.invalid(acc) : Validated.valid(List.copyOf(values));
    }
}
