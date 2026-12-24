package dmx.fun.assertj;

import dmx.fun.Accumulator;
import dmx.fun.Either;
import dmx.fun.Guard;
import dmx.fun.Lazy;
import dmx.fun.NonEmptyList;
import dmx.fun.NonEmptyMap;
import dmx.fun.NonEmptySet;
import dmx.fun.Option;
import dmx.fun.Resource;
import dmx.fun.Result;
import dmx.fun.Try;
import dmx.fun.Tuple2;
import dmx.fun.Tuple3;
import dmx.fun.Tuple4;
import dmx.fun.Validated;
import org.jspecify.annotations.NullMarked;

/**
 * Entry point for AssertJ custom assertions for all dmx-fun types.
 *
 * <p>Use static imports for fluent syntax:
 * <pre>{@code
 * import static dmx.fun.assertj.DmxFunAssertions.assertThat;
 *
 * assertThat(Option.some(42)).isSome().containsValue(42);
 * assertThat(Result.ok("hello")).isOk().containsValue("hello");
 * assertThat(Try.success(1)).isSuccess().containsValue(1);
 * assertThat(Validated.valid("ok")).isValid().containsValue("ok");
 * assertThat(resource).succeedsWith("value");
 * assertThat(guard).accepts("alice").rejects("!!");
 * assertThat(accumulator).hasValue(42).accumulationContains("step1");
 * assertThat(lazy).isNotEvaluated().hasValue(42);
 * assertThat(nonEmptyList).hasHead("a").hasSize(3);
 * assertThat(nonEmptySet).contains("a", "b");
 * assertThat(nonEmptyMap).containsEntry("key", 1);
 * }</pre>
 */
@NullMarked
public final class DmxFunAssertions {

    private DmxFunAssertions() {}

    /**
     * Creates an assertion for an {@link Option}.
     *
     * @param <V>    the value type
     * @param actual the Option to assert on
     * @return a new {@link OptionAssert}
     */
    public static <V> OptionAssert<V> assertThat(Option<V> actual) {
        return new OptionAssert<>(actual);
    }

    /**
     * Creates an assertion for an {@link Either}.
     *
     * @param <L>    the left value type
     * @param <R>    the right value type
     * @param actual the Either to assert on
     * @return a new {@link EitherAssert}
     */
    public static <L, R> EitherAssert<L, R> assertThat(Either<L, R> actual) {
        return new EitherAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Result}.
     *
     * @param <V>    the success value type
     * @param <E>    the error type
     * @param actual the Result to assert on
     * @return a new {@link ResultAssert}
     */
    public static <V, E> ResultAssert<V, E> assertThat(Result<V, E> actual) {
        return new ResultAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Try}.
     *
     * @param <V>    the success value type
     * @param actual the Try to assert on
     * @return a new {@link TryAssert}
     */
    public static <V> TryAssert<V> assertThat(Try<V> actual) {
        return new TryAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Validated}.
     *
     * @param <E>    the error type
     * @param <A>    the value type
     * @param actual the Validated to assert on
     * @return a new {@link ValidatedAssert}
     */
    public static <E, A> ValidatedAssert<E, A> assertThat(Validated<E, A> actual) {
        return new ValidatedAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Tuple2}.
     *
     * @param <A>    the first element type
     * @param <B>    the second element type
     * @param actual the Tuple2 to assert on
     * @return a new {@link Tuple2Assert}
     */
    public static <A, B> Tuple2Assert<A, B> assertThat(Tuple2<A, B> actual) {
        return new Tuple2Assert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Tuple3}.
     *
     * @param <A>    the first element type
     * @param <B>    the second element type
     * @param <C>    the third element type
     * @param actual the Tuple3 to assert on
     * @return a new {@link Tuple3Assert}
     */
    public static <A, B, C> Tuple3Assert<A, B, C> assertThat(Tuple3<A, B, C> actual) {
        return new Tuple3Assert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Tuple4}.
     *
     * @param <A>    the first element type
     * @param <B>    the second element type
     * @param <C>    the third element type
     * @param <D>    the fourth element type
     * @param actual the Tuple4 to assert on
     * @return a new {@link Tuple4Assert}
     */
    public static <A, B, C, D> Tuple4Assert<A, B, C, D> assertThat(Tuple4<A, B, C, D> actual) {
        return new Tuple4Assert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Resource}.
     *
     * @param <T>    the resource value type
     * @param actual the Resource to assert on
     * @return a new {@link ResourceAssert}
     */
    public static <T> ResourceAssert<T> assertThat(Resource<T> actual) {
        return new ResourceAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Guard}.
     *
     * @param <T>    the type of value the guard validates
     * @param actual the Guard to assert on
     * @return a new {@link GuardAssert}
     */
    public static <T> GuardAssert<T> assertThat(Guard<T> actual) {
        return new GuardAssert<>(actual);
    }

    /**
     * Creates an assertion for an {@link Accumulator}.
     *
     * @param <E>    the accumulated side-channel type
     * @param <A>    the primary value type
     * @param actual the Accumulator to assert on
     * @return a new {@link AccumulatorAssert}
     */
    public static <E, A> AccumulatorAssert<E, A> assertThat(Accumulator<E, A> actual) {
        return new AccumulatorAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link Lazy}. Creating it does not evaluate the {@code Lazy}.
     *
     * @param <T>    the type of the lazily evaluated value
     * @param actual the Lazy to assert on
     * @return a new {@link LazyAssert}
     */
    public static <T> LazyAssert<T> assertThat(Lazy<T> actual) {
        return new LazyAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link NonEmptyList}.
     *
     * @param <T>    the element type
     * @param actual the NonEmptyList to assert on
     * @return a new {@link NonEmptyListAssert}
     */
    public static <T> NonEmptyListAssert<T> assertThat(NonEmptyList<T> actual) {
        return new NonEmptyListAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link NonEmptySet}.
     *
     * @param <T>    the element type
     * @param actual the NonEmptySet to assert on
     * @return a new {@link NonEmptySetAssert}
     */
    public static <T> NonEmptySetAssert<T> assertThat(NonEmptySet<T> actual) {
        return new NonEmptySetAssert<>(actual);
    }

    /**
     * Creates an assertion for a {@link NonEmptyMap}.
     *
     * @param <K>    the key type
     * @param <V>    the value type
     * @param actual the NonEmptyMap to assert on
     * @return a new {@link NonEmptyMapAssert}
     */
    public static <K, V> NonEmptyMapAssert<K, V> assertThat(NonEmptyMap<K, V> actual) {
        return new NonEmptyMapAssert<>(actual);
    }
}
