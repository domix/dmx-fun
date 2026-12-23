package dmx.fun;

import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link Option} adheres to the monad and functor laws.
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
class OptionMonadLawsTest {

    private static final List<Integer> INPUTS = List.of(-3, 0, 1, 10, 101);

    private static final List<Option<Integer>> VALUES = List.of(
        Option.some(5), Option.some(200), Option.none());

    private static final List<Function<Integer, Option<Integer>>> FUNCTIONS = List.of(
        x -> Option.some(x * 2),
        x -> x % 2 == 0 ? Option.some(x + 1) : Option.none(),
        _ -> Option.none());

    private static final List<Function<Integer, Integer>> MAPPERS = List.of(
        x -> x + 3,
        x -> x * 2);

    // ---------- Monad ----------

    @Test
    void monad_leftIdentity() {
        for (var a : INPUTS) {
            for (var f : FUNCTIONS) {
                assertThat(Option.some(a).flatMap(f)).isEqualTo(f.apply(a));
            }
        }
    }

    @Test
    void monad_rightIdentity() {
        for (var m : VALUES) {
            assertThat(m.flatMap(x -> Option.some(x))).isEqualTo(m);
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
                assertThat(m.map(f)).isEqualTo(m.flatMap(x -> Option.some(f.apply(x))));
            }
        }
    }
}
