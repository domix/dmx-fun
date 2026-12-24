package dmx.fun;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Gatherer;
import java.util.stream.Stream;
import java.util.stream.StreamSupport;
import org.jspecify.annotations.NullMarked;

/**
 * A disjoint union that is either a {@link Left} or a {@link Right}.
 *
 * <p>{@code Either<L,R>} is a neutral two-track type: neither side carries error
 * semantics. Use it when a computation legitimately returns one of two value types
 * without implying that one side is a failure. For error-handling use cases prefer
 * {@link Result}, which is semantically opinionated ({@code Ok} = success,
 * {@code Err} = failure) and offers richer recovery operations.
 *
 * <p>By convention, {@code map}, {@code flatMap}, and related operations act on
 * the <em>right</em> side. Use {@link #swap()} to flip the sides when you need
 * to operate on the left.
 *
 * <p>This semantic neutrality — and the decision to keep right-biased operations
 * without error/success connotation — is documented in
 * <a href="https://domix.github.io/dmx-fun/adr/adr-007-either-neutral/">
 * ADR-007 — Either as a neutral type with no directional bias</a>.
 *
 * <p>This interface is {@code @NullMarked}: all values — left and right — are
 * non-null by default.
 *
 * @param <L> the type of the left value
 * @param <R> the type of the right value
 */
@NullMarked
public sealed interface Either<L, R> permits Either.Left, Either.Right {

    /**
     * The left variant of {@link Either}.
     *
     * @param <L>   the type of the left value
     * @param <R>   the type of the right value
     * @param value the non-null left value
     */
    record Left<L, R>(L value) implements Either<L, R> {
        /** Validates that {@code value} is non-null. */
        public Left {
            Objects.requireNonNull(value, "Left value must not be null");
        }
    }

    /**
     * The right variant of {@link Either}.
     *
     * @param <L>   the type of the left value
     * @param <R>   the type of the right value
     * @param value the non-null right value
     */
    record Right<L, R>(R value) implements Either<L, R> {
        /** Validates that {@code value} is non-null. */
        public Right {
            Objects.requireNonNull(value, "Right value must not be null");
        }
    }

    // -------------------------------------------------------------------------
    // Factory methods
    // -------------------------------------------------------------------------

    /**
     * Creates a {@link Left} instance wrapping the given value.
     *
     * @param <L>   the left type
     * @param <R>   the right type
     * @param value the non-null left value
     * @return an {@code Either} containing the left value
     * @throws NullPointerException if {@code value} is {@code null}
     */
    static <L, R> Either<L, R> left(L value) {
        return new Left<>(value);
    }

    /**
     * Creates a {@link Right} instance wrapping the given value.
     *
     * @param <L>   the left type
     * @param <R>   the right type
     * @param value the non-null right value
     * @return an {@code Either} containing the right value
     * @throws NullPointerException if {@code value} is {@code null}
     */
    static <L, R> Either<L, R> right(R value) {
        return new Right<>(value);
    }

    /**
     * Converts an {@link Optional} to an {@code Either}: a present value becomes a {@link Right},
     * an empty one becomes a {@link Left} with the value from {@code leftIfEmpty}.
     *
     * @param <L>         the left type
     * @param <R>         the right type
     * @param optional    the optional to convert; must not be {@code null}
     * @param leftIfEmpty provides the left value; called only when {@code optional} is empty; must
     *                    not be {@code null} and must not return {@code null}
     * @return the equivalent {@code Either}
     * @throws NullPointerException if {@code optional} or {@code leftIfEmpty} is {@code null}, or
     *                              if {@code leftIfEmpty} is called and returns {@code null}
     */
    static <L, R> Either<L, R> fromOptional(Optional<? extends R> optional, Supplier<? extends L> leftIfEmpty) {
        Objects.requireNonNull(optional, "optional");
        Objects.requireNonNull(leftIfEmpty, "leftIfEmpty");
        return optional.isPresent()
            ? Either.right(optional.get())
            : Either.left(Objects.requireNonNull(leftIfEmpty.get(), "leftIfEmpty returned null"));
    }

    /**
     * Converts an {@link Option} to an {@code Either}: {@link Option.Some} becomes a {@link Right},
     * {@link Option.None} becomes a {@link Left} with the value from {@code leftIfNone}.
     *
     * <p>{@link Option#toEither(Object)} does the same with a left value that is already computed.
     *
     * @param <L>        the left type
     * @param <R>        the right type
     * @param option     the option to convert; must not be {@code null}
     * @param leftIfNone provides the left value; called only when {@code option} is empty; must not
     *                   be {@code null} and must not return {@code null}
     * @return the equivalent {@code Either}
     * @throws NullPointerException if {@code option} or {@code leftIfNone} is {@code null}, or if
     *                              {@code leftIfNone} is called and returns {@code null}
     */
    static <L, R> Either<L, R> fromOption(Option<? extends R> option, Supplier<? extends L> leftIfNone) {
        Objects.requireNonNull(option, "option");
        Objects.requireNonNull(leftIfNone, "leftIfNone");
        return switch (option) {
            case Option.Some<? extends R> some -> Either.right(some.value());
            case Option.None<? extends R> _    -> Either.left(
                Objects.requireNonNull(leftIfNone.get(), "leftIfNone returned null"));
        };
    }

    /**
     * Converts a {@link Result} to an {@code Either}: {@link Result.Ok} becomes a {@link Right},
     * {@link Result.Err} becomes a {@link Left}. This is the inverse of {@link #toResult()}.
     *
     * @param <L>    the left type, which is the error type of the result
     * @param <R>    the right type, which is the value type of the result
     * @param result the result to convert; must not be {@code null}
     * @return the equivalent {@code Either}
     * @throws NullPointerException if {@code result} is {@code null}
     */
    static <L, R> Either<L, R> fromResult(Result<? extends R, ? extends L> result) {
        Objects.requireNonNull(result, "result");
        return switch (result) {
            case Result.Ok<? extends R, ? extends L> ok   -> Either.right(ok.value());
            case Result.Err<? extends R, ? extends L> err -> Either.left(err.error());
        };
    }

    /**
     * Converts a {@link Try} to an {@code Either}: {@link Try.Success} becomes a {@link Right},
     * {@link Try.Failure} becomes a {@link Left} with its exception mapped by {@code leftMapper}.
     *
     * <p>{@link Try#toEither()} does the same and keeps the exception as the left value.
     *
     * @param <L>        the left type
     * @param <R>        the right type
     * @param t          the try to convert; must not be {@code null}
     * @param leftMapper maps the exception to the left value; must not be {@code null} and must not
     *                   return {@code null}
     * @return the equivalent {@code Either}
     * @throws NullPointerException if {@code t} or {@code leftMapper} is {@code null}, or if
     *                              {@code leftMapper} returns {@code null}
     */
    static <L, R> Either<L, R> fromTry(Try<? extends R> t, Function<? super Throwable, ? extends L> leftMapper) {
        Objects.requireNonNull(t, "t");
        Objects.requireNonNull(leftMapper, "leftMapper");
        return switch (t) {
            case Try.Success<? extends R> success -> Either.right(success.value());
            case Try.Failure<? extends R> failure -> Either.left(
                Objects.requireNonNull(leftMapper.apply(failure.cause()), "leftMapper returned null"));
        };
    }

    // -------------------------------------------------------------------------
    // Sequence and traverse
    // -------------------------------------------------------------------------

    /**
     * Transforms an iterable of {@code Either<L, R>} into a single {@code Either<L, List<R>>}.
     * Stops at the first {@link Left} and returns it. If every element is a {@link Right}, returns
     * a {@code Right} with an unmodifiable list of the values in encounter order.
     *
     * @param <L>     the left type
     * @param <R>     the right type
     * @param eithers the iterable of eithers; must not be {@code null} and must not contain
     *                {@code null} elements
     * @return {@code Right(List<R>)} if all elements are {@code Right}, or the first {@code Left}
     * @throws NullPointerException if {@code eithers} is {@code null} or a {@code null} element is
     *                              reached
     */
    static <L, R> Either<L, List<R>> sequence(Iterable<Either<L, R>> eithers) {
        Objects.requireNonNull(eithers, "eithers");
        return sequence(StreamSupport.stream(eithers.spliterator(), false));
    }

    /**
     * Transforms a stream of {@code Either<L, R>} into a single {@code Either<L, List<R>>}.
     * Stops at the first {@link Left} and returns it, without consuming the rest of the stream. If
     * every element is a {@link Right}, returns a {@code Right} with an unmodifiable list of the
     * values in encounter order. The stream is closed in all cases.
     *
     * @param <L>     the left type
     * @param <R>     the right type
     * @param eithers the stream of eithers; must not be {@code null} and must not contain
     *                {@code null} elements
     * @return {@code Right(List<R>)} if all elements are {@code Right}, or the first {@code Left}
     * @throws NullPointerException if {@code eithers} is {@code null} or a {@code null} element is
     *                              reached
     */
    static <L, R> Either<L, List<R>> sequence(Stream<Either<L, R>> eithers) {
        Objects.requireNonNull(eithers, "eithers");
        return traverse(eithers, either -> Objects.requireNonNull(either, "eithers contains null element"));
    }

    /**
     * Maps each element of an iterable through {@code mapper} and collects the right values into a
     * single {@code Either<L, List<B>>}. Stops at the first {@link Left} the mapper returns.
     *
     * @param <A>    the input element type
     * @param <L>    the left type
     * @param <B>    the mapped right type
     * @param values the iterable of input values; must not be {@code null}
     * @param mapper maps each value to an {@code Either}; must not be {@code null} and must not
     *               return {@code null}
     * @return {@code Right(List<B>)} if every mapping is {@code Right}, or the first {@code Left}
     * @throws NullPointerException if {@code values} or {@code mapper} is {@code null}, or if
     *                              {@code mapper} returns {@code null}
     */
    static <A, L, B> Either<L, List<B>> traverse(Iterable<A> values, Function<? super A, Either<L, B>> mapper) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        return traverse(StreamSupport.stream(values.spliterator(), false), mapper);
    }

    /**
     * Maps each element of a stream through {@code mapper} and collects the right values into a
     * single {@code Either<L, List<B>>}. Stops at the first {@link Left} the mapper returns,
     * without consuming the rest of the stream. The stream is closed in all cases.
     *
     * @param <A>    the input element type
     * @param <L>    the left type
     * @param <B>    the mapped right type
     * @param values the stream of input values; must not be {@code null}
     * @param mapper maps each value to an {@code Either}; must not be {@code null} and must not
     *               return {@code null}
     * @return {@code Right(List<B>)} if every mapping is {@code Right}, or the first {@code Left}
     * @throws NullPointerException if {@code values} or {@code mapper} is {@code null}, or if
     *                              {@code mapper} returns {@code null}
     */
    static <A, L, B> Either<L, List<B>> traverse(Stream<A> values, Function<? super A, Either<L, B>> mapper) {
        Objects.requireNonNull(values, "values");
        Objects.requireNonNull(mapper, "mapper");
        try (var gathered = values.gather(Gatherer.<A, ArrayList<B>, Either<L, List<B>>>ofSequential(
                ArrayList::new,
                (state, element, downstream) -> {
                    var mapped = Objects.requireNonNull(mapper.apply(element), "traverse mapper must not return null");
                    return switch (mapped) {
                        case Left<L, B> left -> {
                            downstream.push(Either.left(left.value()));
                            yield false;
                        }
                        case Right<L, B> right -> state.add(right.value());
                    };
                },
                (state, downstream) -> downstream.push(Either.right(List.copyOf(state)))
        ))) {
            return gathered.findFirst().orElseThrow();
        }
    }

    // -------------------------------------------------------------------------
    // Predicates
    // -------------------------------------------------------------------------

    /**
     * Returns {@code true} if this is a {@link Left}.
     *
     * @return {@code true} for {@code Left}, {@code false} for {@code Right}
     */
    default boolean isLeft() {
        return this instanceof Left;
    }

    /**
     * Returns {@code true} if this is a {@link Right}.
     *
     * @return {@code true} for {@code Right}, {@code false} for {@code Left}
     */
    default boolean isRight() {
        return this instanceof Right;
    }

    // -------------------------------------------------------------------------
    // Extraction
    // -------------------------------------------------------------------------

    /**
     * Returns the left value.
     *
     * @return the left value
     * @throws NoSuchElementException if this is a {@link Right}
     */
    default L getLeft() {
        return switch (this) {
            case Left<L, R> left -> left.value();
            case Right<L, R> _ -> throw new NoSuchElementException("No left value present. This Either is Right.");
        };
    }

    /**
     * Returns the right value.
     *
     * @return the right value
     * @throws NoSuchElementException if this is a {@link Left}
     */
    default R getRight() {
        return switch (this) {
            case Right<L, R> right -> right.value();
            case Left<L, R> _ -> throw new NoSuchElementException("No right value present. This Either is Left.");
        };
    }

    /**
     * Returns the right value if present, or {@code fallback} if this is a {@link Left}.
     *
     * @param fallback the non-null value returned when this is {@code Left}
     * @return the right value, or {@code fallback}
     * @throws NullPointerException if {@code fallback} is {@code null}
     */
    default R getRightOrElse(R fallback) {
        Objects.requireNonNull(fallback, "fallback");
        return switch (this) {
            case Right<L, R> right -> right.value();
            case Left<L, R> _      -> fallback;
        };
    }

    /**
     * Returns the right value if present, or the value supplied by {@code supplier} if this
     * is a {@link Left}. The supplier is called lazily — only when this is {@code Left}.
     *
     * @param supplier provides the fallback value; must not be {@code null} and must not return {@code null}
     * @return the right value, or the result of {@code supplier}
     * @throws NullPointerException if {@code supplier} is {@code null} or returns {@code null}
     */
    default R getRightOrElseGet(Supplier<? extends R> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        return switch (this) {
            case Right<L, R> right -> right.value();
            case Left<L, R> _      -> Objects.requireNonNull(supplier.get(), "supplier returned null");
        };
    }

    /**
     * Returns the left value if present, or {@code fallback} if this is a {@link Right}.
     *
     * @param fallback the non-null value returned when this is {@code Right}
     * @return the left value, or {@code fallback}
     * @throws NullPointerException if {@code fallback} is {@code null}
     */
    default L getLeftOrElse(L fallback) {
        Objects.requireNonNull(fallback, "fallback");
        return switch (this) {
            case Left<L, R> left -> left.value();
            case Right<L, R> _   -> fallback;
        };
    }

    /**
     * Returns the left value if present, or the value supplied by {@code supplier} if this
     * is a {@link Right}. The supplier is called lazily — only when this is {@code Right}.
     *
     * @param supplier provides the fallback value; must not be {@code null} and must not return {@code null}
     * @return the left value, or the result of {@code supplier}
     * @throws NullPointerException if {@code supplier} is {@code null} or returns {@code null}
     */
    default L getLeftOrElseGet(Supplier<? extends L> supplier) {
        Objects.requireNonNull(supplier, "supplier");
        return switch (this) {
            case Left<L, R> left -> left.value();
            case Right<L, R> _   -> Objects.requireNonNull(supplier.get(), "supplier returned null");
        };
    }

    // -------------------------------------------------------------------------
    // Transformation
    // -------------------------------------------------------------------------

    /**
     * Applies {@code onLeft} if this is {@link Left}, or {@code onRight} if this is
     * {@link Right}, and returns the result.
     *
     * @param <T>     the result type
     * @param onLeft  function applied to the left value
     * @param onRight function applied to the right value
     * @return the result of whichever function was applied
     */
    default <T> T fold(
            Function<? super L, ? extends T> onLeft,
            Function<? super R, ? extends T> onRight) {
        Objects.requireNonNull(onLeft, "onLeft");
        Objects.requireNonNull(onRight, "onRight");
        return switch (this) {
            case Left<L, R> left   -> onLeft.apply(left.value());
            case Right<L, R> right -> onRight.apply(right.value());
        };
    }

    /**
     * Maps the right value using {@code mapper}, leaving a {@link Left} unchanged.
     *
     * @param <R2>   the new right type
     * @param mapper function applied to the right value; must not be {@code null} and must not return {@code null}
     * @return a new {@code Either} with the mapped right value, or the original {@code Left}
     * @throws NullPointerException if {@code mapper} is {@code null} or returns {@code null}
     */
    default <R2> Either<L, R2> map(Function<? super R, ? extends R2> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Left<L, R> left   -> Either.left(left.value());
            case Right<L, R> right -> Either.right(
                Objects.requireNonNull(mapper.apply(right.value()), "mapper returned null"));
        };
    }

    /**
     * Maps the left value using {@code mapper}, leaving a {@link Right} unchanged.
     *
     * @param <L2>   the new left type
     * @param mapper function applied to the left value; must not be {@code null} and must not return {@code null}
     * @return a new {@code Either} with the mapped left value, or the original {@code Right}
     * @throws NullPointerException if {@code mapper} is {@code null} or returns {@code null}
     */
    default <L2> Either<L2, R> mapLeft(Function<? super L, ? extends L2> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Left<L, R> left   ->
                Either.left(
                    Objects.requireNonNull(
                        mapper.apply(left.value()),
                        "mapper returned null"
                    )
                );
            case Right<L, R> right -> Either.right(right.value());
        };
    }

    /**
     * Applies {@code mapper} to the right value and returns the resulting {@code Either},
     * leaving a {@link Left} unchanged. This is the monadic bind for the right track.
     *
     * @param <R2>   the new right type
     * @param mapper function that returns an {@code Either} for the right value
     * @return the result of {@code mapper} applied to the right value, or the original {@code Left}
     */
    default <R2> Either<L, R2> flatMap(
            Function<? super R, ? extends Either<? extends L, ? extends R2>> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Left<L, R> left   -> Either.left(left.value());
            case Right<L, R> right -> {
                @SuppressWarnings("unchecked")
                Either<L, R2> result = (Either<L, R2>) mapper.apply(right.value());
                yield Objects.requireNonNull(result, "mapper returned null");
            }
        };
    }

    /**
     * Applies {@code mapper} to the left value and returns the resulting {@code Either},
     * leaving a {@link Right} unchanged. This is the monadic bind for the left track,
     * symmetric with {@link #flatMap(Function)}.
     *
     * @param <L2>   the new left type
     * @param mapper function that returns an {@code Either} for the left value;
     *               must not be {@code null} and must not return {@code null}
     * @return the result of {@code mapper} applied to the left value, or the original {@code Right}
     * @throws NullPointerException if {@code mapper} is {@code null} or returns {@code null}
     */
    default <L2> Either<L2, R> flatMapLeft(
            Function<? super L, ? extends Either<? extends L2, ? extends R>> mapper) {
        Objects.requireNonNull(mapper, "mapper");
        return switch (this) {
            case Right<L, R> right -> Either.right(right.value());
            case Left<L, R> left -> {
                @SuppressWarnings("unchecked")
                Either<L2, R> result = (Either<L2, R>) mapper.apply(left.value());
                yield Objects.requireNonNull(result, "mapper returned null");
            }
        };
    }

    /**
     * Combines the right values of this {@code Either} and {@code other} into a {@link Tuple2}.
     * If either one is a {@link Left}, returns the first one, this {@code Either} before
     * {@code other}.
     *
     * @param <B>   the right type of {@code other}
     * @param other the {@code Either} to combine with; must not be {@code null}
     * @return {@code Right(Tuple2(r, b))} if both are {@code Right}, otherwise the first {@code Left}
     * @throws NullPointerException if {@code other} is {@code null}
     */
    default <B> Either<L, Tuple2<R, B>> zip(Either<? extends L, ? extends B> other) {
        Objects.requireNonNull(other, "other");
        return flatMap(r -> other.map(b -> new Tuple2<>(r, b)));
    }

    /**
     * Swaps the two sides: {@link Left} becomes {@link Right} and vice versa.
     *
     * @return an {@code Either<R,L>} with the sides swapped
     */
    default Either<R, L> swap() {
        return switch (this) {
            case Left<L, R> left   -> Either.right(left.value());
            case Right<L, R> right -> Either.left(right.value());
        };
    }

    // -------------------------------------------------------------------------
    // Side effects
    // -------------------------------------------------------------------------

    /**
     * Executes {@code action} if this is a {@link Right}, then returns {@code this} unchanged.
     *
     * @param action consumer applied to the right value
     * @return this {@code Either}
     */
    default Either<L, R> peek(Consumer<? super R> action) {
        Objects.requireNonNull(action, "action");
        if (this instanceof Right<L, R>(R value)) {
            action.accept(value);
        }
        return this;
    }

    /**
     * Executes {@code action} if this is a {@link Left}, then returns {@code this} unchanged.
     *
     * @param action consumer applied to the left value
     * @return this {@code Either}
     */
    default Either<L, R> peekLeft(Consumer<? super L> action) {
        Objects.requireNonNull(action, "action");
        if (this instanceof Left<L, R>(L value)) {
            action.accept(value);
        }
        return this;
    }

    // -------------------------------------------------------------------------
    // Conversion
    // -------------------------------------------------------------------------

    /**
     * Converts this {@code Either} to an {@link Option}: {@link Right} becomes
     * {@link Option#some(Object)}, {@link Left} becomes {@link Option#none()}.
     *
     * @return an {@code Option} containing the right value, or empty
     */
    default Option<R> toOption() {
        return switch (this) {
            case Right<L, R> right -> Option.some(right.value());
            case Left<L, R> _      -> Option.none();
        };
    }

    /**
     * Converts this {@code Either} to a {@link Result}.
     *
     * <p>{@link Right} maps to {@link Result.Ok}; {@link Left} maps to {@link Result.Err}.
     * This is the inverse of {@link Result#toEither()}.
     *
     * @return a {@code Result<R, L>} equivalent of this {@code Either}
     */
    default Result<R, L> toResult() {
        return switch (this) {
            case Right<L, R> right -> Result.ok(right.value());
            case Left<L, R> left   -> Result.err(left.value());
        };
    }

    /**
     * Converts this {@code Either} to a {@link Validated}.
     *
     * <p>{@link Right} maps to {@link Validated#valid}; {@link Left} maps to
     * {@link Validated#invalid}. Useful for bringing a neutral {@code Either} into
     * the error-accumulating validation world.
     *
     * @return a {@code Validated<L, R>} equivalent of this {@code Either}
     */
    default Validated<L, R> toValidated() {
        return switch (this) {
            case Right<L, R> right -> Validated.valid(right.value());
            case Left<L, R> left   -> Validated.invalid(left.value());
        };
    }

    /**
     * Converts this {@code Either} to a standard {@link Optional Optional&lt;R&gt;}.
     *
     * <p>{@link Right Right(r)} maps to {@link Optional#of(Object) Optional.of(r)};
     * {@link Left} maps to {@link Optional#empty()}, discarding the left value.
     *
     * <p>Example:
     * <pre>{@code
     * Either.<String, Integer>right(42).toOptional(); // Optional.of(42)
     * Either.<String, Integer>left("err").toOptional(); // Optional.empty()
     * }</pre>
     *
     * @return an {@code Optional} containing the right value, or empty if this is {@code Left}
     */
    default Optional<R> toOptional() {
        return switch (this) {
            case Right<L, R> right -> Optional.of(right.value());
            case Left<L, R> _      -> Optional.empty();
        };
    }

    /**
     * Returns this {@code Either} as a single-element or empty {@link Stream}.
     *
     * <p>{@link Right Right(r)} produces {@code Stream.of(r)};
     * {@link Left} produces {@code Stream.empty()}.
     * Useful for integrating into stream pipelines without an explicit filter.
     *
     * <p>Example:
     * <pre>{@code
     * Stream<Either<String, Integer>> eithers = ...;
     * List<Integer> rights = eithers
     *     .flatMap(Either::stream)
     *     .toList();
     * }</pre>
     *
     * @return a one-element stream of the right value, or an empty stream
     */
    default Stream<R> stream() {
        return switch (this) {
            case Right<L, R> right -> Stream.of(right.value());
            case Left<L, R> _      -> Stream.empty();
        };
    }

    /**
     * Returns this {@code Either} as a single-element or empty {@link Stream} of the left value.
     *
     * <p>{@link Left Left(l)} produces {@code Stream.of(l)};
     * {@link Right} produces {@code Stream.empty()}.
     * Symmetric with {@link #stream()}, which operates on the right track.
     *
     * <p>Example:
     * <pre>{@code
     * Stream<Either<String, Integer>> eithers = ...;
     * List<String> lefts = eithers
     *     .flatMap(Either::streamLeft)
     *     .toList();
     * }</pre>
     *
     * @return a one-element stream of the left value, or an empty stream
     */
    default Stream<L> streamLeft() {
        return switch (this) {
            case Left<L, R> left -> Stream.of(left.value());
            case Right<L, R> _   -> Stream.empty();
        };
    }

    /**
     * Converts this {@code Either} to a {@link Try}.
     *
     * <p>{@link Right Right(r)} maps to {@link Try#success(Object) Try.success(r)};
     * {@link Left Left(l)} maps to {@link Try#failure(Throwable) Try.failure(leftMapper(l))}.
     *
     * <p>Example:
     * <pre>{@code
     * Either.<String, Integer>right(1).toTry(IllegalStateException::new); // Try.success(1)
     * Either.<String, Integer>left("bad").toTry(IllegalStateException::new); // Try.failure(...)
     * }</pre>
     *
     * @param leftMapper function that converts the left value into a {@link Throwable};
     *                   must not be {@code null} and must not return {@code null}
     * @return a {@code Try<R>} equivalent of this {@code Either}
     * @throws NullPointerException if {@code leftMapper} is {@code null} or returns {@code null}
     */
    default Try<R> toTry(Function<? super L, ? extends Throwable> leftMapper) {
        Objects.requireNonNull(leftMapper, "leftMapper");
        return switch (this) {
            case Right<L, R> right -> Try.success(right.value());
            case Left<L, R> left   -> Try.failure(
                Objects.requireNonNull(leftMapper.apply(left.value()), "leftMapper returned null")
            );
        };
    }

    // -------------------------------------------------------------------------
    // Terminal side effects
    // -------------------------------------------------------------------------

    /**
     * Executes one of the provided consumers depending on whether this is a {@link Left}
     * or a {@link Right}, then discards the result. This is the terminal, side-effecting
     * counterpart to {@link #fold(Function, Function)}.
     *
     * <p>Example:
     * <pre>{@code
     * either.match(
     *     left  -> log.warn("Left: {}", left),
     *     right -> process(right)
     * );
     * }</pre>
     *
     * @param onLeft  consumer executed when this is {@code Left}; must not be {@code null}
     * @param onRight consumer executed when this is {@code Right}; must not be {@code null}
     * @throws NullPointerException if {@code onLeft} or {@code onRight} is {@code null}
     */
    default void match(Consumer<? super L> onLeft, Consumer<? super R> onRight) {
        Objects.requireNonNull(onLeft, "onLeft");
        Objects.requireNonNull(onRight, "onRight");
        switch (this) {
            case Left<L, R> left   -> onLeft.accept(left.value());
            case Right<L, R> right -> onRight.accept(right.value());
        }
    }
}
