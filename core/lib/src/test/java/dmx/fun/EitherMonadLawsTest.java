package dmx.fun;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link Either} adheres to the monad and functor laws.
 *
 * <p>{@code map} and {@code flatMap} act on the right side, so {@code return} is
 * {@link Either#right(Object)}.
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
class EitherMonadLawsTest {

    private static final List<Integer> INPUTS = List.of(-3, 0, 1, 10, 101);

    private static final List<Either<String, Integer>> VALUES = List.of(
        Either.right(5), Either.right(200), Either.left("start"));

    private static final List<Function<Integer, Either<String, Integer>>> FUNCTIONS = List.of(
        x -> Either.right(x * 2),
        x -> x % 2 == 0 ? Either.right(x + 1) : Either.left("odd"),
        x -> x > 100 ? Either.left("too-big") : Either.right(x - 3));

    private static final List<Function<Integer, Integer>> MAPPERS = List.of(
        x -> x + 3,
        x -> x * 2);

    // ---------- Monad ----------

    @Test
    void monad_leftIdentity() {
        for (var a : INPUTS) {
            for (var f : FUNCTIONS) {
                assertThat(Either.<String, Integer>right(a).flatMap(f)).isEqualTo(f.apply(a));
            }
        }
    }

    @Test
    void monad_rightIdentity() {
        for (var m : VALUES) {
            assertThat(m.flatMap(x -> Either.<String, Integer>right(x))).isEqualTo(m);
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
                assertThat(m.map(f)).isEqualTo(m.flatMap(x -> Either.<String, Integer>right(f.apply(x))));
            }
        }
    }
}
