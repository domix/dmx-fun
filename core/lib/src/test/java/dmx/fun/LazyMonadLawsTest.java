package dmx.fun;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link Lazy} adheres to the monad and functor laws.
 *
 * <p>{@code Lazy} has no {@code equals}, so two instances are considered equal when evaluating them
 * gives the same value or throws the same exception. Every check starts from new instances, and
 * building either side of a law must not evaluate anything.
 *
 * <h3>Monad laws:</h3>
 * <ul>
 *   <li><b>Left identity:</b>  {@code return(a).flatMap(f) == f(a)}</li>
 *   <li><b>Right identity:</b> {@code m.flatMap(return) == m}</li>
 *   <li><b>Associativity:</b>  {@code m.flatMap(f).flatMap(g) == m.flatMap(x -> f(x).flatMap(g))}</li>
 * </ul>
 *
 * <h3>Functor laws:</h3>
 * <ul>
 *   <li><b>Identity:</b>    {@code m.map(id) == m}</li>
 *   <li><b>Composition:</b> {@code m.map(g).map(f) == m.map(x -> f(g(x)))}</li>
 * </ul>
 *
 * <p>Each law is checked for every combination of the values and functions below, which
 * include evaluations that throw.
 */
class LazyMonadLawsTest {

    private static final RuntimeException START = new IllegalStateException("start");
    private static final RuntimeException ODD = new IllegalArgumentException("odd");

    private static final List<Integer> INPUTS = List.of(-3, 0, 1, 10, 101);

    // Suppliers, because a Lazy remembers its value once evaluated.
    private static final List<Supplier<Lazy<Integer>>> VALUES = List.of(
        () -> Lazy.of(() -> 5),
        () -> Lazy.of(() -> 200),
        () -> Lazy.of(() -> {
            throw START;
        }));

    private static final List<Function<Integer, Lazy<? extends Integer>>> FUNCTIONS = List.of(
        x -> Lazy.of(() -> x * 2),
        x -> Lazy.of(() -> {
            if (x % 2 != 0) {
                throw ODD;
            }
            return x + 1;
        }));

    private static final List<Function<Integer, Integer>> MAPPERS = List.of(
        x -> x + 3,
        x -> x * 2);

    // ---------- Monad ----------

    @Test
    void monad_leftIdentity() {
        for (var a : INPUTS) {
            for (var f : FUNCTIONS) {
                assertSameOutcome(Lazy.of(() -> a).flatMap(f), f.apply(a));
            }
        }
    }

    @Test
    void monad_rightIdentity() {
        for (var m : VALUES) {
            assertSameOutcome(m.get().flatMap(x -> Lazy.of(() -> x)), m.get());
        }
    }

    @Test
    void monad_associativity() {
        for (var m : VALUES) {
            for (var f : FUNCTIONS) {
                for (var g : FUNCTIONS) {
                    assertSameOutcome(
                        m.get().flatMap(f).flatMap(g),
                        m.get().flatMap(x -> f.apply(x).flatMap(g)));
                }
            }
        }
    }

    // ---------- Functor ----------

    @Test
    void functor_identity() {
        for (var m : VALUES) {
            assertSameOutcome(m.get().map(x -> x), m.get());
        }
    }

    @Test
    void functor_composition() {
        for (var m : VALUES) {
            for (var f : MAPPERS) {
                for (var g : MAPPERS) {
                    assertSameOutcome(m.get().map(g).map(f), m.get().map(x -> f.apply(g.apply(x))));
                }
            }
        }
    }

    // ---------- Compatibility ----------

    @Test
    void map_equalsTo_flatMapWithUnit() {
        for (var m : VALUES) {
            for (var f : MAPPERS) {
                assertSameOutcome(m.get().map(f), m.get().flatMap(x -> Lazy.of(() -> f.apply(x))));
            }
        }
    }

    // ---------- Laziness ----------

    @Test
    void mapAndFlatMap_shouldNotEvaluate_untilGet() {
        var evaluations = new AtomicInteger();
        var lazy = Lazy.of(evaluations::incrementAndGet)
            .map(x -> x + evaluations.incrementAndGet())
            .flatMap(x -> Lazy.of(() -> x + evaluations.incrementAndGet()));

        assertThat(evaluations).hasValue(0);
        assertThat(lazy.get()).isEqualTo(6);
        assertThat(evaluations).hasValue(3);
    }

    private static void assertSameOutcome(Lazy<? extends Integer> left, Lazy<? extends Integer> right) {
        assertThat(left.isEvaluated()).isFalse();
        assertThat(right.isEvaluated()).isFalse();
        assertThat(outcome(left)).isEqualTo(outcome(right));
    }

    private static Object outcome(Lazy<? extends Integer> lazy) {
        try {
            return lazy.get();
        } catch (RuntimeException e) {
            return e;
        }
    }
}
