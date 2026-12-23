package dmx.fun;

import java.util.function.BiFunction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TryZipTest {

    // ── zip (two-way) ─────────────────────────────────────────────────────────

    @Test
    void zip_bothSuccess_returnsTuple2() {
        var result = Try.zip(Try.success(1), Try.success("a"));
        assertEquals(Try.success(new Tuple2<>(1, "a")), result);
    }

    @Test
    void zip_firstFailure_returnsFirstCause() {
        var cause = new RuntimeException("e1");
        var result = Try.zip(Try.failure(cause), Try.success("a"));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zip_secondFailure_returnsSecondCause() {
        var cause = new RuntimeException("e2");
        var result = Try.zip(Try.success(1), Try.failure(cause));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zip_bothFailure_returnsFirstCause() {
        var cause1 = new RuntimeException("e1");
        var cause2 = new RuntimeException("e2");
        var result = Try.zip(Try.failure(cause1), Try.failure(cause2));
        assertTrue(result.isFailure());
        assertEquals(cause1, result.getCause());
    }

    @Test
    void zip_nullArgument_throwsNullPointerException() {
        assertThrows(NullPointerException.class, () -> Try.zip(null, Try.success(1)));
        assertThrows(NullPointerException.class, () -> Try.zip(Try.success(1), null));
    }

    // ── zip3 ─────────────────────────────────────────────────────────────────

    @Test
    void zip3_allSuccess_returnsTuple3() {
        var result = Try.zip3(Try.success(1), Try.success("a"), Try.success(true));
        assertEquals(Try.success(new Tuple3<>(1, "a", true)), result);
    }

    @Test
    void zip3_firstFailure_returnsFirstCause() {
        var cause = new RuntimeException("e1");
        var result = Try.zip3(Try.failure(cause), Try.success("a"), Try.success(true));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zip3_secondFailure_returnsSecondCause() {
        var cause = new RuntimeException("e2");
        var result = Try.zip3(Try.success(1), Try.failure(cause), Try.success(true));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zip3_thirdFailure_returnsThirdCause() {
        var cause = new RuntimeException("e3");
        var result = Try.zip3(Try.success(1), Try.success("a"), Try.failure(cause));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zip3_failFast_firstFailureWins() {
        var cause1 = new RuntimeException("e1");
        var cause2 = new RuntimeException("e2");
        var cause3 = new RuntimeException("e3");
        var result = Try.zip3(Try.failure(cause1), Try.failure(cause2), Try.failure(cause3));
        assertTrue(result.isFailure());
        assertEquals(cause1, result.getCause());
    }

    @Test
    void zip3_nullArgument_throwsNullPointerException() {
        assertThrows(NullPointerException.class, () -> Try.zip3(null, Try.success(1), Try.success(2)));
        assertThrows(NullPointerException.class, () -> Try.zip3(Try.success(1), null, Try.success(2)));
        assertThrows(NullPointerException.class, () -> Try.zip3(Try.success(1), Try.success(2), null));
    }

    // ── zipWith3 ──────────────────────────────────────────────────────────────

    @Test
    void zipWith3_allSuccess_appliesCombiner() {
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.success(1), Try.success(2), Try.success(3),
            (a, b, c) -> "sum=" + (a + b + c));
        assertEquals(Try.success("sum=6"), result);
    }

    @Test
    void zipWith3_firstFailure_returnsThatCause() {
        var cause = new RuntimeException("e1");
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.failure(cause), Try.success(2), Try.success(3),
            (a, b, c) -> "sum=" + (a + b + c));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zipWith3_secondFailure_returnsThatCause() {
        var cause = new RuntimeException("e2");
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.success(1), Try.failure(cause), Try.success(3),
            (a, b, c) -> "sum=" + (a + b + c));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zipWith3_thirdFailure_returnsThatCause() {
        var cause = new RuntimeException("e3");
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.success(1), Try.success(2), Try.failure(cause),
            (a, b, c) -> "sum=" + (a + b + c));
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zipWith3_failFast_firstFailureWins() {
        var cause1 = new RuntimeException("e1");
        var cause2 = new RuntimeException("e2");
        var cause3 = new RuntimeException("e3");
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.failure(cause1), Try.failure(cause2), Try.failure(cause3),
            (a, b, c) -> "sum=" + (a + b + c));
        assertTrue(result.isFailure());
        assertEquals(cause1, result.getCause());
    }

    @Test
    void zipWith3_nullCombiner_throwsNullPointerException() {
        assertThrows(NullPointerException.class,
            () -> Try.zipWith3(Try.success(1), Try.success(2), Try.success(3), null));
    }

    @Test
    void zipWith3_nullArgument_throwsNullPointerException() {
        assertThrows(NullPointerException.class,
            () -> Try.zipWith3(null, Try.success(1), Try.success(2), (a, b, c) -> a));
    }

    @Test
    void zipWith3_combinerThrows_returnsFailureWithCause() {
        var cause = new RuntimeException("combiner");
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.success(1), Try.success(2), Try.success(3),
            (a, b, c) -> { throw cause; });
        assertTrue(result.isFailure());
        assertEquals(cause, result.getCause());
    }

    @Test
    void zipWith3_combinerReturnsNull_returnsSuccessWithNull() {
        var result = Try.<Integer, Integer, Integer, String>zipWith3(
            Try.success(1), Try.success(2), Try.success(3),
            (a, b, c) -> null);
        assertTrue(result.isSuccess());
        assertEquals(Try.success(null), result);
    }

    // ── zipWith / map2 / map3 ─────────────────────────────────────────────────

    @Test
    void zipWith_and_map2_combineBothValues_inOrder() {
        assertEquals(Try.success(7), Try.<Integer>success(10).zipWith(Try.<Integer>success(3), (a, b) -> a - b));
        assertEquals(Try.success(7), Try.map2(Try.<Integer>success(10), Try.<Integer>success(3), (a, b) -> a - b));
    }

    @Test
    void zipWith_and_map2_returnTheFirstError_withoutCallingTheCombiner() {
        var e1 = new RuntimeException("e1");
        var e2 = new RuntimeException("e2");
        var good = Try.<Integer>success(1);
        var bad1 = Try.<Integer>failure(e1);
        var bad2 = Try.<Integer>failure(e2);
        BiFunction<Integer, Integer, Integer> notCalled = (_, _) -> {
            throw new AssertionError("combiner must not be called");
        };

        assertEquals(bad1, bad1.zipWith(good, notCalled));
        assertEquals(bad2, good.zipWith(bad2, notCalled));
        assertEquals(bad1, bad1.zipWith(bad2, notCalled));
        assertEquals(bad1, Try.map2(bad1, bad2, notCalled));
    }

    @Test
    void zipWith_and_map2_nullArguments_throwNullPointerException() {
        var good = Try.<Integer>success(1);
        assertThrows(NullPointerException.class, () -> good.zipWith(null, Integer::sum));
        assertThrows(NullPointerException.class, () -> good.zipWith(good, null));
        assertThrows(NullPointerException.class, () -> Try.map2(null, good, Integer::sum));
        assertThrows(NullPointerException.class, () -> Try.map2(good, null, Integer::sum));
        assertThrows(NullPointerException.class, () -> Try.map2(good, good, null));
    }

    @Test
    void map3_combinesTheValues_orReturnsTheFirstError() {
        var e1 = new RuntimeException("e1");
        var e2 = new RuntimeException("e2");
        var good = Try.<Integer>success(2);
        var bad1 = Try.<Integer>failure(e1);
        var bad2 = Try.<Integer>failure(e2);

        assertEquals(Try.success("2-2-2"), Try.map3(good, good, good, (a, b, c) -> a + "-" + b + "-" + c));
        assertEquals(bad1, Try.map3(good, bad1, bad2, (a, b, c) -> a + b + c));
    }

    @Test
    void zipWith_combinerThrows_returnsFailureWithCause() {
        var boom = new IllegalStateException("boom");
        assertEquals(Try.failure(boom), Try.success(1).zipWith(Try.success(2), (_, _) -> {
            throw boom;
        }));
    }

    @Test
    void zipWith_combinerReturnsNull_returnsSuccessWithNull() {
        assertEquals(Try.success(null), Try.success(1).zipWith(Try.success(2), (_, _) -> null));
    }
}
