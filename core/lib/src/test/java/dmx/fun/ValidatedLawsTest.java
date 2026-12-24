package dmx.fun;

import java.util.List;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that {@link Validated} adheres to the functor laws, and that {@code combine} and
 * {@code product} behave as an applicative.
 *
 * <p>The monad laws are not the yardstick for this type. {@code Validated} exists to accumulate
 * errors, and that needs both sides to be independent. {@code flatMap} cannot accumulate, because
 * its second step needs the value of the first, so it stops at the first error and gives a
 * different result than {@code combine}. The last test pins down that difference.
 *
 * <h3>Functor laws:</h3>
 * <ul>
 *   <li><b>Identity:</b>    {@code m.map(id) == m}</li>
 *   <li><b>Composition:</b> {@code m.map(g).map(f) == m.map(x -> f(g(x)))}</li>
 * </ul>
 *
 * <h3>Applicative laws,</h3>
 * with {@code valid(u)} as the unit and an associative error merge:
 * <ul>
 *   <li><b>Identity:</b>      combining with a valid unit, on either side, changes nothing</li>
 *   <li><b>Homomorphism:</b>  combining two valid values is applying the function to them</li>
 *   <li><b>Associativity:</b> grouping does not change the value or the errors</li>
 *   <li><b>Naturality:</b>    mapping before {@code product} equals mapping after it</li>
 * </ul>
 */
class ValidatedLawsTest {

    /** Associative but not commutative, so the tests also check the order of the errors. */
    private static final BinaryOperator<String> MERGE = (a, b) -> a + "," + b;

    private static final List<Validated<String, Integer>> VALUES = List.of(
        Validated.valid(5), Validated.valid(-2), Validated.invalid("e1"), Validated.invalid("e2"));

    private static final List<Function<Integer, Integer>> MAPPERS = List.of(
        x -> x + 3,
        x -> x * 2);

    // ---------- Functor ----------

    @Test
    void functor_identity() {
        for (var v : VALUES) {
            assertThat(v.map(x -> x)).isEqualTo(v);
        }
    }

    @Test
    void functor_composition() {
        for (var v : VALUES) {
            for (var f : MAPPERS) {
                for (var g : MAPPERS) {
                    assertThat(v.map(g).map(f)).isEqualTo(v.map(x -> f.apply(g.apply(x))));
                }
            }
        }
    }

    // ---------- Applicative ----------

    @Test
    void applicative_identity() {
        var unit = Validated.<String, String>valid("unit");
        for (var v : VALUES) {
            assertThat(unit.combine(v, MERGE, (_, x) -> x)).isEqualTo(v);
            assertThat(v.combine(unit, MERGE, (x, _) -> x)).isEqualTo(v);
        }
    }

    @Test
    void applicative_homomorphism() {
        var a = Validated.<String, Integer>valid(7);
        var b = Validated.<String, Integer>valid(3);
        assertThat(a.combine(b, MERGE, (x, y) -> x - y)).isEqualTo(Validated.valid(7 - 3));
    }

    @Test
    void applicative_associativity() {
        for (var a : VALUES) {
            for (var b : VALUES) {
                for (var c : VALUES) {
                    var left = a.product(b, MERGE).combine(c, MERGE, (ab, z) -> new Tuple3<>(ab._1(), ab._2(), z));
                    var right = a.combine(b.product(c, MERGE), MERGE, (x, bc) -> new Tuple3<>(x, bc._1(), bc._2()));
                    assertThat(left).isEqualTo(right);
                }
            }
        }
    }

    @Test
    void applicative_naturality() {
        for (var a : VALUES) {
            for (var b : VALUES) {
                for (var f : MAPPERS) {
                    for (var g : MAPPERS) {
                        assertThat(a.map(f).product(b.map(g), MERGE)).isEqualTo(
                            a.product(b, MERGE).map(t -> new Tuple2<>(f.apply(t._1()), g.apply(t._2()))));
                    }
                }
            }
        }
    }

    // ---------- Accumulation ----------

    @Test
    void combine_accumulatesInOrder_whereFlatMapStopsAtTheFirstError() {
        var first = Validated.<String, Integer>invalid("e1");
        var second = Validated.<String, Integer>invalid("e2");

        assertThat(first.combine(second, MERGE, Integer::sum)).isEqualTo(Validated.invalid("e1,e2"));
        assertThat(first.flatMap(x -> second.map(y -> x + y))).isEqualTo(Validated.invalid("e1"));
    }
}
