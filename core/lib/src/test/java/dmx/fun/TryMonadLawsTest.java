package dmx.fun;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies that {@link Try} adheres to the monad and functor laws.
 *
 * <p>The laws hold up to exception capture: {@code flatMap} turns an exception thrown by its
 * function into a {@link Try.Failure}, while calling the function directly throws. So left identity
 * compares with {@code f(a)} evaluated under the same capture. The other laws hold as they are.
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
 * <p>Each law is checked for every combination of the values and functions below, which cover both
 * variants as input and as output.
 */
class TryMonadLawsTest {

    // Shared instances: two failures are equal when they carry the same exception.
    private static final RuntimeException START = new IllegalStateException("start");
    private static final RuntimeException ODD = new IllegalArgumentException("odd");
    private static final RuntimeException THROWN = new UnsupportedOperationException("thrown");

    private static final List<Integer> INPUTS = List.of(-3, 0, 1, 10, 101);

    private static final List<Try<Integer>> VALUES = List.of(
        Try.success(5), Try.success(200), Try.failure(START));

    private static final List<Function<Integer, Try<Integer>>> FUNCTIONS = List.of(
        x -> Try.success(x * 2),
        x -> x % 2 == 0 ? Try.success(x + 1) : Try.failure(ODD),
        _ -> {
            throw THROWN;
        });

    private static final List<Function<Integer, Integer>> MAPPERS = List.of(
        x -> x + 3,
        x -> x * 2,
        _ -> {
            throw THROWN;
        });

    // ---------- Monad ----------

    @Test
    void monad_leftIdentity() {
        for (var a : INPUTS) {
            for (var f : FUNCTIONS) {
                assertThat(Try.success(a).flatMap(f)).isEqualTo(captured(f, a));
            }
        }
    }

    @Test
    void monad_leftIdentity_needsCapture_whenTheFunctionThrows() {
        Function<Integer, Try<Integer>> f = _ -> {
            throw THROWN;
        };
        assertThat(Try.success(1).flatMap(f)).isEqualTo(Try.failure(THROWN));
        assertThatThrownBy(() -> f.apply(1)).isSameAs(THROWN);
    }

    @Test
    void monad_rightIdentity() {
        for (var m : VALUES) {
            assertThat(m.flatMap(x -> Try.success(x))).isEqualTo(m);
        }
    }

    @Test
    void monad_associativity() {
        for (var m : VALUES) {
            for (var f : FUNCTIONS) {
                for (var g : FUNCTIONS) {
                    assertThat(m.flatMap(f).flatMap(g))
                        .isEqualTo(m.flatMap(x -> f.apply(x).flatMap(g)));
                }
            }
        }
    }

    // ---------- Functor ----------

    @Test
    void functor_identity() {
        for (var m : VALUES) {
            assertThat(m.map(x -> x)).isEqualTo(m);
        }
    }

    @Test
    void functor_composition() {
        for (var m : VALUES) {
            for (var f : MAPPERS) {
                for (var g : MAPPERS) {
                    assertThat(m.map(g).map(f)).isEqualTo(m.map(x -> f.apply(g.apply(x))));
                }
            }
        }
    }

    // ---------- Compatibility ----------

    @Test
    void map_equalsTo_flatMapWithUnit() {
        for (var m : VALUES) {
            for (var f : MAPPERS) {
                assertThat(m.map(f)).isEqualTo(m.flatMap(x -> Try.success(f.apply(x))));
            }
        }
    }

    private static Try<Integer> captured(Function<Integer, Try<Integer>> f, Integer a) {
        try {
            return f.apply(a);
        } catch (RuntimeException e) {
            return Try.failure(e);
        }
    }
}
