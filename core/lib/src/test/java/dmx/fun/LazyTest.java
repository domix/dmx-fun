package dmx.fun;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LazyTest {

    // ---------- construction ----------

    @Test
    void of_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> Lazy.of(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void of_doesNotEvaluateSupplierEagerly() {
        var calls = new AtomicInteger(0);
        Lazy.of(() -> { calls.incrementAndGet(); return "x"; });
        assertThat(calls.get()).isEqualTo(0);
    }

    // ---------- get / memoization ----------

    @Test
    void get_evaluatesSupplierOnFirstCall() {
        var lazy = Lazy.of(() -> "hello");
        assertThat(lazy.get()).isEqualTo("hello");
    }

    @Test
    void get_supplierCalledExactlyOnce() {
        var calls = new AtomicInteger(0);
        var lazy = Lazy.of(() -> { calls.incrementAndGet(); return "v"; });
        lazy.get();
        lazy.get();
        lazy.get();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void get_nullReturningSupplier_throwsNullPointerException() {
        var lazy = Lazy.of(() -> null);
        assertThatThrownBy(lazy::get).isInstanceOf(NullPointerException.class);
    }

    @Test
    void get_throwingSupplier_supplierCalledExactlyOnce() {
        var calls = new AtomicInteger(0);
        var lazy = Lazy.<String>of(() -> { calls.incrementAndGet(); throw new IllegalStateException("boom"); });
        assertThatThrownBy(lazy::get).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(lazy::get).isInstanceOf(IllegalStateException.class);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void get_throwingSupplier_sameExceptionRethrownOnSubsequentCalls() {
        var ex = new IllegalStateException("boom");
        var lazy = Lazy.<String>of(() -> { throw ex; });
        assertThatThrownBy(lazy::get).isSameAs(ex);
        assertThatThrownBy(lazy::get).isSameAs(ex);
    }

    @Test
    void get_nullReturningSupplier_supplierCalledExactlyOnce() {
        var calls = new AtomicInteger(0);
        var lazy = Lazy.of(() -> { calls.incrementAndGet(); return null; });
        assertThatThrownBy(lazy::get).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(lazy::get).isInstanceOf(NullPointerException.class);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void get_throwingError_propagatesErrorWithoutWrapping() {
        var lazy = Lazy.<String>of(() -> { throw new OutOfMemoryError("oom"); });
        assertThatThrownBy(lazy::get).isInstanceOf(OutOfMemoryError.class);
    }

    // ---------- isEvaluated ----------

    @Test
    void isEvaluated_falseBeforeGet() {
        var lazy = Lazy.of(() -> 42);
        assertThat(lazy.isEvaluated()).isFalse();
    }

    @Test
    void isEvaluated_trueAfterGet() {
        var lazy = Lazy.of(() -> 42);
        lazy.get();
        assertThat(lazy.isEvaluated()).isTrue();
    }

    @Test
    void isEvaluated_trueAfterThrowingGet() {
        var lazy = Lazy.<String>of(() -> { throw new RuntimeException("x"); });
        assertThatThrownBy(lazy::get).isInstanceOf(RuntimeException.class);
        assertThat(lazy.isEvaluated()).isTrue();
    }

    // ---------- map ----------

    @Test
    void map_appliesFunctionToValue() {
        var lazy = Lazy.of(() -> "hello").map(String::toUpperCase);
        assertThat(lazy.get()).isEqualTo("HELLO");
    }

    @Test
    void map_isLazy_doesNotEvaluateUntilGet() {
        var calls = new AtomicInteger(0);
        var mapped = Lazy.of(() -> { calls.incrementAndGet(); return "x"; })
            .map(s -> s + "!");
        assertThat(calls.get()).isEqualTo(0);
        mapped.get();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void map_nullFunction_throwsNullPointerException() {
        assertThatThrownBy(() -> Lazy.of(() -> "x").map(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("mapper");
    }

    @Test
    void map_nullReturningFunction_throwsNullPointerException() {
        var lazy = Lazy.of(() -> "x").map(s -> null);
        assertThatThrownBy(lazy::get).isInstanceOf(NullPointerException.class);
    }

    // ---------- flatMap ----------

    @Test
    void flatMap_chainsLazily() {
        var lazy = Lazy.of(() -> 3)
            .flatMap(n -> Lazy.of(() -> n * 10));
        assertThat(lazy.get()).isEqualTo(30);
    }

    @Test
    void flatMap_isLazy_doesNotEvaluateUntilGet() {
        var calls = new AtomicInteger(0);
        var chained = Lazy.of(() -> { calls.incrementAndGet(); return 1; })
            .flatMap(n -> Lazy.of(() -> n + 1));
        assertThat(calls.get()).isEqualTo(0);
        chained.get();
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void flatMap_nullFunction_throwsNullPointerException() {
        assertThatThrownBy(() -> Lazy.of(() -> "x").flatMap(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("mapper");
    }

    @Test
    void flatMap_nullReturningFunction_throwsNullPointerException() {
        var lazy = Lazy.of(() -> "x").flatMap(s -> null);
        assertThatThrownBy(lazy::get).isInstanceOf(NullPointerException.class);
    }

    // ---------- zip / zipWith ----------

    @Test
    void zip_combinesBothValues() {
        assertThat(Lazy.of(() -> 1).zip(Lazy.of(() -> "a")).get()).isEqualTo(new Tuple2<>(1, "a"));
    }

    @Test
    void zipWith_appliesCombiner_inOrder() {
        assertThat(Lazy.of(() -> 10).zipWith(Lazy.of(() -> 3), (a, b) -> a - b).get()).isEqualTo(7);
    }

    @Test
    void zipWith_isLazy_andEvaluatesEverythingOnce_leftFirst() {
        var calls = new ArrayList<String>();
        var left = recording(calls, "left", 1);
        var right = recording(calls, "right", 2);
        var zipped = left.zipWith(right, (a, b) -> {
            calls.add("combiner");
            return a + b;
        });

        assertThat(calls).isEmpty();
        assertThat(zipped.isEvaluated()).isFalse();

        assertThat(zipped.get()).isEqualTo(3);
        assertThat(zipped.get()).isEqualTo(3);
        assertThat(left.get() + right.get()).isEqualTo(3);
        assertThat(calls).containsExactly("left", "right", "combiner");
    }

    @Test
    void zip_reusesAnAlreadyEvaluatedSide() {
        var calls = new ArrayList<String>();
        var left = recording(calls, "left", 1);
        left.get();

        assertThat(left.zip(recording(calls, "right", 2)).get()).isEqualTo(new Tuple2<>(1, 2));
        assertThat(calls).containsExactly("left", "right");
    }

    @Test
    void zip_leftThrows_rightIsNotEvaluated() {
        var boom = new IllegalStateException("boom");
        var right = Lazy.of(() -> 2);
        var zipped = Lazy.<Integer>of(() -> { throw boom; }).zip(right);

        assertThatThrownBy(zipped::get).isSameAs(boom);
        assertThat(right.isEvaluated()).isFalse();
    }

    @Test
    void zip_nullArguments_throwNullPointerException() {
        var lazy = Lazy.of(() -> 1);
        assertThatThrownBy(() -> lazy.zip(null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("other");
        assertThatThrownBy(() -> lazy.zipWith(null, (a, b) -> a))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("other");
        assertThatThrownBy(() -> lazy.zipWith(lazy, null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("combiner");
        assertThatThrownBy(() -> lazy.zipWith(lazy, (_, _) -> null).get())
            .isInstanceOf(NullPointerException.class).hasMessageContaining("combiner returned null");
    }

    // ---------- sequence ----------

    @Test
    void sequence_isLazy_andEvaluatesEachElementOnce_inOrder() {
        var calls = new ArrayList<String>();
        var lazies = List.of(recording(calls, "a", 1), recording(calls, "b", 2), recording(calls, "c", 3));
        var sequenced = Lazy.sequence(lazies);

        assertThat(calls).isEmpty();
        assertThat(sequenced.isEvaluated()).isFalse();

        assertThat(sequenced.get()).containsExactly(1, 2, 3);
        assertThat(sequenced.get()).containsExactly(1, 2, 3);
        assertThat(lazies.getFirst().get()).isEqualTo(1);
        assertThat(calls).containsExactly("a", "b", "c");
    }

    @Test
    void sequence_empty_returnsEmptyList() {
        assertThat(Lazy.sequence(List.<Lazy<Integer>>of()).get()).isEmpty();
    }

    @Test
    void sequence_returnsUnmodifiableList() {
        var values = Lazy.sequence(List.of(Lazy.of(() -> 1))).get();
        assertThatThrownBy(() -> values.add(2)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void sequence_stopsAtTheFirstElementThatThrows() {
        var boom = new IllegalStateException("boom");
        var last = Lazy.of(() -> 3);
        var sequenced = Lazy.sequence(List.of(Lazy.of(() -> 1), Lazy.of(() -> { throw boom; }), last));

        assertThatThrownBy(sequenced::get).isSameAs(boom);
        assertThat(last.isEvaluated()).isFalse();
    }

    @Test
    void sequence_ignoresLaterChangesToTheSource() {
        var source = new ArrayList<>(List.of(Lazy.of(() -> 1)));
        var sequenced = Lazy.sequence(source);
        source.add(Lazy.of(() -> 2));

        assertThat(sequenced.get()).containsExactly(1);
    }

    @Test
    void sequence_nullArguments_throwNullPointerException() {
        assertThatThrownBy(() -> Lazy.sequence(null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("lazies");
        var withNull = new ArrayList<Lazy<Integer>>();
        withNull.add(null);
        assertThatThrownBy(() -> Lazy.sequence(withNull))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("null elements");
    }

    private static Lazy<Integer> recording(List<String> calls, String name, int value) {
        return Lazy.of(() -> {
            calls.add(name);
            return value;
        });
    }

    // ---------- toOption ----------

    @Test
    void toOption_returnsSomeWithValue() {
        var opt = Lazy.of(() -> "value").toOption();
        assertThat(opt.isDefined()).isTrue();
        assertThat(opt.get()).isEqualTo("value");
    }

    @Test
    void toOption_throwingSupplier_propagatesException() {
        var lazy = Lazy.<String>of(() -> { throw new IllegalStateException("boom"); });
        assertThatThrownBy(lazy::toOption).isInstanceOf(IllegalStateException.class);
    }

    // ---------- toTry ----------

    @Test
    void toTry_successfulSupplier_returnsSuccess() {
        var t = Lazy.of(() -> 42).toTry();
        assertThat(t.isSuccess()).isTrue();
        assertThat(t.get()).isEqualTo(42);
    }

    @Test
    void toTry_throwingSupplier_returnsFailure() {
        var lazy = Lazy.of(() -> { throw new IllegalStateException("boom"); });
        var t = lazy.toTry();
        assertThat(t.isFailure()).isTrue();
        assertThat(t.getCause().getMessage()).isEqualTo("boom");
    }

    @Test
    void toTry_calledMultipleTimes_returnsSameCachedInstance() {
        var lazy = Lazy.of(() -> "v");
        assertThat(lazy.toTry()).isSameAs(lazy.toTry());
    }

    @Test
    void toTry_throwingSupplier_calledMultipleTimes_supplierCalledExactlyOnce() {
        var calls = new AtomicInteger(0);
        var lazy = Lazy.<String>of(() -> { calls.incrementAndGet(); throw new RuntimeException("x"); });
        lazy.toTry();
        lazy.toTry();
        assertThat(calls.get()).isEqualTo(1);
    }

    // ---------- toResult ----------

    @Test
    void toResult_successfulSupplier_returnsOk() {
        var r = Lazy.of(() -> 42).toResult();
        assertThat(r.isOk()).isTrue();
        assertThat(r.get()).isEqualTo(42);
    }

    @Test
    void toResult_throwingSupplier_returnsErr() {
        var lazy = Lazy.<Integer>of(() -> { throw new IllegalStateException("boom"); });
        var r = lazy.toResult();
        assertThat(r.isError()).isTrue();
        assertThat(r.getError().getMessage()).isEqualTo("boom");
    }

    @Test
    void toResult_withMapper_successfulSupplier_returnsOk() {
        var r = Lazy.of(() -> 7).toResult(Throwable::getMessage);
        assertThat(r.isOk()).isTrue();
        assertThat(r.get()).isEqualTo(7);
    }

    @Test
    void toResult_withMapper_throwingSupplier_appliesMapper() {
        var lazy = Lazy.<Integer>of(() -> { throw new IllegalArgumentException("bad"); });
        var r = lazy.toResult(Throwable::getMessage);
        assertThat(r.isError()).isTrue();
        assertThat(r.getError()).isEqualTo("bad");
    }

    @Test
    void toResult_withMapper_nullMapper_throwsNullPointerException() {
        assertThatThrownBy(() -> Lazy.of(() -> "x").toResult(null))
            .isInstanceOf(NullPointerException.class);
    }

    // ---------- fromFuture ----------

    @Test
    void fromFuture_completedFuture_defersUntilGet() {
        var calls = new AtomicInteger(0);
        var future = CompletableFuture.supplyAsync(() -> { calls.incrementAndGet(); return 42; });
        var lazy = Lazy.fromFuture(future);
        // fromFuture itself does not block or evaluate
        assertThat(lazy.get()).isEqualTo(42);
        assertThat(lazy.isEvaluated()).isTrue();
    }

    @Test
    void fromFuture_nullFuture_throwsNullPointerException() {
        assertThatThrownBy(() -> Lazy.fromFuture(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void fromFuture_failedFuture_getOrThrowRethrowsCause() {
        var future = CompletableFuture.<String>failedFuture(new IllegalStateException("fail"));
        var lazy = Lazy.fromFuture(future);
        assertThatThrownBy(lazy::get).isInstanceOf(RuntimeException.class);
    }

    @Test
    void fromFuture_failedFuture_runtimeExceptionPreservedAsIs() {
        var cause = new IllegalStateException("fail");
        var lazy = Lazy.fromFuture(CompletableFuture.<String>failedFuture(cause));
        assertThatThrownBy(lazy::get).isSameAs(cause);
    }

    @Test
    void fromFuture_failedFuture_sameExceptionRethrownOnSubsequentCalls() {
        var cause = new IllegalStateException("fail");
        var lazy = Lazy.fromFuture(CompletableFuture.<String>failedFuture(cause));
        assertThatThrownBy(lazy::get).isSameAs(cause);
        assertThatThrownBy(lazy::get).isSameAs(cause);
    }

    @Test
    void fromFuture_failedFutureWithError_propagatesErrorWithoutWrapping() {
        var error = new OutOfMemoryError("oom");
        var lazy = Lazy.fromFuture(CompletableFuture.<String>failedFuture(error));
        assertThatThrownBy(lazy::get).isInstanceOf(OutOfMemoryError.class);
    }

    @Test
    void fromFuture_failedFutureWithCheckedException_wrapsInRuntimeException() {
        var cause = new Exception("checked");
        var future = new CompletableFuture<String>();
        future.completeExceptionally(cause);
        var lazy = Lazy.fromFuture(future);
        assertThatThrownBy(lazy::get)
            .isInstanceOf(RuntimeException.class)
            .hasCause(cause);
    }

    @Test
    void fromFuture_cancelledFuture_throwsCancellationException() {
        var future = new CompletableFuture<String>();
        future.cancel(true);
        var lazy = Lazy.fromFuture(future);
        assertThatThrownBy(lazy::get).isInstanceOf(CancellationException.class);
    }

    @Test
    void fromFuture_failedFuture_isEvaluatedTrueAfterGet() {
        var lazy = Lazy.fromFuture(CompletableFuture.<String>failedFuture(new RuntimeException("x")));
        assertThatThrownBy(lazy::get).isInstanceOf(RuntimeException.class);
        assertThat(lazy.isEvaluated()).isTrue();
    }

    // ---------- toFuture ----------

    @Test
    void toFuture_notYetEvaluated_returnsAsyncFuture() throws Exception {
        var lazy = Lazy.of(() -> "async");
        var future = lazy.toFuture();
        assertThat(future.get()).isEqualTo("async");
        assertThat(lazy.isEvaluated()).isTrue();
    }

    @Test
    void toFuture_alreadyEvaluated_returnsAlreadyCompletedFuture() throws Exception {
        var lazy = Lazy.of(() -> "cached");
        lazy.get(); // force evaluation
        var future = lazy.toFuture();
        assertThat(future.isDone()).isTrue();
        assertThat(future.get()).isEqualTo("cached");
    }

    @Test
    void toFuture_alreadyEvaluatedFailure_returnsFailedFuture() {
        var lazy = Lazy.<String>of(() -> { throw new RuntimeException("x"); });
        assertThatThrownBy(lazy::get).isInstanceOf(RuntimeException.class);
        assertThat(lazy.toFuture().isCompletedExceptionally()).isTrue();
    }

    @Test
    void toFuture_supplierCalledOnceAcrossGetAndToFuture() throws Exception {
        var calls = new AtomicInteger(0);
        var lazy = Lazy.of(() -> { calls.incrementAndGet(); return "x"; });
        lazy.get();
        lazy.toFuture().get();
        assertThat(calls.get()).isEqualTo(1);
    }

    // ---------- toString ----------

    @Test
    void toString_beforeEvaluation_returnsPlaceholder() {
        assertThat(Lazy.of(() -> "x").toString()).isEqualTo("Lazy[?]");
    }

    @Test
    void toString_afterEvaluation_containsValue() {
        var lazy = Lazy.of(() -> "hello");
        lazy.get();
        assertThat(lazy.toString()).isEqualTo("Lazy[hello]");
    }

    @Test
    void toString_afterFailure_returnsFailurePlaceholder() {
        var lazy = Lazy.<String>of(() -> { throw new RuntimeException("x"); });
        assertThatThrownBy(lazy::get).isInstanceOf(RuntimeException.class);
        assertThat(lazy.toString()).isEqualTo("Lazy[!]");
    }

    // ---------- get: checked exception wrapping ----------

    @Test
    void get_throwingCheckedException_wrapsInRuntimeException() {
        var cause = new IOException("checked");
        var lazy = Lazy.<String>of(() -> sneakyThrow(cause));
        assertThatThrownBy(lazy::get)
            .isInstanceOf(RuntimeException.class)
            .hasCause(cause);
    }

    // ---------- get: interrupt flag on checked-exception wrapping ----------

    @Test
    void get_throwingInterruptedException_wrapsAndRestoresInterruptFlag() {
        var interruption = new InterruptedException("stop");
        var lazy = Lazy.<String>of(() -> sneakyThrow(interruption));
        try {
            assertThatThrownBy(lazy::get)
                .isExactlyInstanceOf(RuntimeException.class)
                .hasCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // do not leak the flag into other tests
        }
    }

    @Test
    void get_throwingCheckedExceptionCausedByInterruption_restoresInterruptFlag() {
        var wrapped = new ExecutionException(new InterruptedException("stop"));
        var lazy = Lazy.<String>of(() -> sneakyThrow(wrapped));
        try {
            assertThatThrownBy(lazy::get)
                .isExactlyInstanceOf(RuntimeException.class)
                .hasCause(wrapped);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void get_onDerivedLazy_restoresInterruptFlagOnEveryCall() {
        var one = Lazy.of(() -> 1);
        var derived = Map.<String, Lazy<?>>of(
            "map", interrupted().map(x -> x),
            "flatMap", interrupted().flatMap(x -> Lazy.of(() -> x)),
            "zip", interrupted().zip(one),
            "zip, right side", one.zip(interrupted()),
            "zipWith", interrupted().zipWith(one, Integer::sum),
            "sequence", Lazy.sequence(List.of(one, interrupted())),
            "fromFuture", Lazy.fromFuture(CompletableFuture.failedFuture(new InterruptedException())));

        derived.forEach((name, lazy) -> {
            var first = failureAndInterruptFlag(lazy);
            var second = failureAndInterruptFlag(lazy);

            assertThat(first._2()).as("%s, first get()", name).isTrue();
            assertThat(second._2()).as("%s, second get()", name).isTrue();
            assertThat(second._1()).as(name).isSameAs(first._1())
                .hasCauseInstanceOf(InterruptedException.class);
        });
    }

    private static Lazy<Integer> interrupted() {
        return Lazy.of(() -> LazyTest.<RuntimeException, Integer>sneakyThrow(new InterruptedException()));
    }

    /** Calls {@code get()} with the interrupt flag clear, and leaves it clear. */
    private static Tuple2<Throwable, Boolean> failureAndInterruptFlag(Lazy<?> lazy) {
        Thread.interrupted();
        try {
            lazy.get();
            throw new AssertionError("get() should have thrown");
        } catch (RuntimeException e) {
            return new Tuple2<>(e, Thread.interrupted());
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void get_throwingCheckedExceptionWithoutInterruption_leavesInterruptFlagClear() {
        var lazy = Lazy.<String>of(() -> sneakyThrow(new IOException("checked")));

        assertThatThrownBy(lazy::get).isInstanceOf(RuntimeException.class);
        assertThat(Thread.currentThread().isInterrupted()).isFalse();
    }

    @Test
    void fromFuture_failedFutureWithInterruptedException_restoresInterruptFlag() {
        var interruption = new InterruptedException("stop");
        var lazy = Lazy.fromFuture(CompletableFuture.<String>failedFuture(interruption));
        try {
            assertThatThrownBy(lazy::get)
                .isInstanceOf(RuntimeException.class)
                .hasRootCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    // ---------- toOptional ----------

    @Test
    void toOptional_successfulSupplier_returnsPresent() {
        Optional<Integer> opt = Lazy.of(() -> 42).toOptional();
        assertThat(opt).isPresent().hasValue(42);
    }

    @Test
    void toOptional_throwingSupplier_propagatesException() {
        var lazy = Lazy.<String>of(() -> { throw new IllegalStateException("boom"); });
        assertThatThrownBy(lazy::toOptional).isInstanceOf(IllegalStateException.class);
    }

    // ---------- toEither ----------

    @Test
    void toEither_successfulSupplier_returnsRight() {
        Either<Throwable, Integer> e = Lazy.of(() -> 42).toEither();
        assertThat(e.isRight()).isTrue();
        assertThat(e.getRight()).isEqualTo(42);
    }

    @Test
    void toEither_throwingSupplier_returnsLeft() {
        var lazy = Lazy.<Integer>of(() -> { throw new IllegalStateException("boom"); });
        Either<Throwable, Integer> e = lazy.toEither();
        assertThat(e.isLeft()).isTrue();
        assertThat(e.getLeft())
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("boom");
    }

    @Test
    void toEither_withMapper_successfulSupplier_returnsRight() {
        Either<String, Integer> e = Lazy.of(() -> 7).toEither(Throwable::getMessage);
        assertThat(e.isRight()).isTrue();
        assertThat(e.getRight()).isEqualTo(7);
    }

    @Test
    void toEither_withMapper_throwingSupplier_appliesMapper() {
        var lazy = Lazy.<Integer>of(() -> { throw new IllegalArgumentException("bad"); });
        Either<String, Integer> e = lazy.toEither(Throwable::getMessage);
        assertThat(e.isLeft()).isTrue();
        assertThat(e.getLeft()).isEqualTo("bad");
    }

    @Test
    void toEither_withMapper_nullMapper_throwsNullPointerException() {
        assertThatThrownBy(() -> Lazy.of(() -> "x").toEither(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("errorMapper");
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable, T> T sneakyThrow(Throwable t) throws E {
        throw (E) t;
    }
}
