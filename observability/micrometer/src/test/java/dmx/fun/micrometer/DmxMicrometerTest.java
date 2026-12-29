package dmx.fun.micrometer;

import dmx.fun.Guard;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import java.util.concurrent.CompletionException;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DmxMicrometerTest {

    private final MeterRegistry registry = new SimpleMeterRegistry();
    private final DmxMicrometer dmx = DmxMicrometer.of(registry);

    @Test
    void of_nullRegistry_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxMicrometer.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("registry");
    }

    @Test
    void recordTry_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.recordTry(null, Tags.empty(), () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void recordTry_nullTags_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.recordTry("op", null, () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("tags");
    }

    @Test
    void recordTry_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.recordTry("op", Tags.empty(), null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("supplier");
    }

    @Test
    void recordResult_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.recordResult(null, Tags.empty(), () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void recordResult_nullTags_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.recordResult("op", null, () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("tags");
    }

    @Test
    void recordResult_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.recordResult("op", Tags.empty(), null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("supplier");
    }

    // ── recordTry — success ────────────────────────────────────────────────────

    @Test
    void recordTry_success_returnsSuccessValue() {
        var result = dmx.recordTry("op", Tags.empty(), () -> "ok");

        assertThat(result).containsValue("ok");
    }

    @Test
    void recordTry_success_incrementsSuccessCounter() {
        dmx.recordTry("op", Tags.empty(), () -> "ok");

        var counter = registry.get("op.count").tag("outcome", "success").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void recordTry_success_recordsDurationTimer() {
        dmx.recordTry("op", Tags.empty(), () -> "ok");

        var timer = registry.get("op.duration").tag("outcome", "success").timer();
        assertThat(timer.count()).isEqualTo(1L);
    }

    @Test
    void recordTry_success_noFailureCounter() {
        dmx.recordTry("op", Tags.empty(), () -> "ok");

        assertThat(registry.find("op.failure").counters()).isEmpty();
    }

    // ── recordTry — failure ────────────────────────────────────────────────────

    @Test
    void recordTry_failure_returnsFailure() {
        var boom = new IOException("boom");
        var result = dmx.recordTry("op", Tags.empty(), () -> { throw boom; });

        assertThat(result).failsWith(IOException.class);
        assertThat(result.getCause()).isSameAs(boom);
    }

    @Test
    void recordTry_failure_incrementsFailureCounter() {
        dmx.recordTry("op", Tags.empty(), () -> { throw new IOException("boom"); });

        var counter = registry.get("op.count").tag("outcome", "failure").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void recordTry_failure_recordsDurationTimer() {
        dmx.recordTry("op", Tags.empty(), () -> { throw new RuntimeException("boom"); });

        var timer = registry.get("op.duration").tag("outcome", "failure").timer();
        assertThat(timer.count()).isEqualTo(1L);
    }

    @Test
    void recordTry_failure_incrementsExceptionCounter() {
        dmx.recordTry("op", Tags.empty(), () -> { throw new IOException("boom"); });

        var counter = registry.get("op.failure").tag("exception", "IOException").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void recordTry_failure_exceptionCounterTaggedWithSimpleClassName() {
        dmx.recordTry("op", Tags.empty(), () -> { throw new IllegalArgumentException("bad"); });

        var counter = registry.get("op.failure").tag("exception", "IllegalArgumentException").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void of_withCustomClassifier_usesClassifierForExceptionTag() {
        var customDmx = DmxMicrometer.of(registry, cause ->
            cause instanceof IOException ? "io" : "other"
        );
        customDmx.recordTry("op", Tags.empty(), () -> { throw new IOException("boom"); });

        var counter = registry.get("op.failure").tag("exception", "io").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void of_withCustomClassifier_nullClassifier_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxMicrometer.of(registry, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("exceptionClassifier");
    }

    // ── custom tags ────────────────────────────────────────────────────────────

    @Test
    void recordTry_customTags_propagatedToAllMetrics() {
        var tags = Tags.of("service", "payments");
        dmx.recordTry("op", tags, () -> "ok");

        var counter = registry.get("op.count")
            .tags("service", "payments", "outcome", "success")
            .counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void recordTry_customTags_propagatedToFailureCounter() {
        var tags = Tags.of("service", "payments");
        dmx.recordTry("op", tags, () -> { throw new IOException("boom"); });

        var counter = registry.get("op.failure")
            .tags("service", "payments", "exception", "IOException")
            .counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    // ── multiple calls ─────────────────────────────────────────────────────────

    @Test
    void recordTry_multipleSuccesses_counterAccumulates() {
        dmx.recordTry("op", Tags.empty(), () -> "a");
        dmx.recordTry("op", Tags.empty(), () -> "b");
        dmx.recordTry("op", Tags.empty(), () -> "c");

        var counter = registry.get("op.count").tag("outcome", "success").counter();
        assertThat(counter.count()).isEqualTo(3.0);
    }

    // ── recordResult ───────────────────────────────────────────────────────────

    @Test
    void recordResult_success_returnsOk() {
        var result = dmx.recordResult("op", Tags.empty(), () -> "ok");

        assertThat(result).containsValue("ok");
    }

    @Test
    void recordResult_failure_returnsErr() {
        var result = dmx.recordResult("op", Tags.empty(),
            () -> { throw new IOException("boom"); });

        assertThat(result).isErr();
        assertThat(result.getError()).isInstanceOf(IOException.class);
    }

    @Test
    void recordResult_recordsSameMetricsAsTry() {
        dmx.recordResult("op", Tags.empty(), () -> "ok");

        var counter = registry.get("op.count").tag("outcome", "success").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void recordTry_concurrentCalls_accumulateSuccessFailureAndDurationMetrics() {
        int totalCalls = 500;

        IntStream.range(0, totalCalls).parallel().forEach(i ->
            dmx.recordTry("op.concurrent", Tags.of("component", "test"), () -> {
                if (i % 3 == 0) throw new IOException("boom");
                return "ok";
            })
        );

        long expectedFailures = IntStream.range(0, totalCalls).filter(i -> i % 3 == 0).count();
        long expectedSuccesses = totalCalls - expectedFailures;

        var success = registry.get("op.concurrent.count")
            .tags("component", "test", "outcome", "success")
            .counter();
        var failure = registry.get("op.concurrent.count")
            .tags("component", "test", "outcome", "failure")
            .counter();
        var exception = registry.get("op.concurrent.failure")
            .tags("component", "test", "exception", "IOException")
            .counter();
        var successTimer = registry.get("op.concurrent.duration")
            .tags("component", "test", "outcome", "success")
            .timer();
        var failureTimer = registry.get("op.concurrent.duration")
            .tags("component", "test", "outcome", "failure")
            .timer();

        assertThat(success.count()).isEqualTo((double) expectedSuccesses);
        assertThat(failure.count()).isEqualTo((double) expectedFailures);
        assertThat(exception.count()).isEqualTo((double) expectedFailures);
        assertThat(successTimer.count()).isEqualTo(expectedSuccesses);
        assertThat(failureTimer.count()).isEqualTo(expectedFailures);
    }

    // ── recordTry — fatal throwables ───────────────────────────────────────────

    @Test
    void recordTry_interruptedException_isRethrownWithInterruptFlagSet() {
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> dmx.recordTry("op", Tags.empty(), () -> { throw interruption; }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // do not leak the flag into other tests
        }
    }

    @Test
    void recordTry_fatalError_isRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.recordTry("op", Tags.empty(), () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    @Test
    void recordTry_fatalError_recordsFailureMetricsBeforeRethrowing() {
        assertThatThrownBy(() -> dmx.recordTry("op", Tags.empty(), () -> {
            throw new StackOverflowError("deep");
        })).isInstanceOf(StackOverflowError.class);

        assertThat(registry.get("op.count").tag("outcome", "failure").counter().count())
            .isEqualTo(1.0);
        assertThat(registry.get("op.duration").tag("outcome", "failure").timer().count())
            .isEqualTo(1L);
        assertThat(registry.get("op.failure").tag("exception", "StackOverflowError").counter().count())
            .isEqualTo(1.0);
    }

    @Test
    void recordTry_nonFatalError_staysFailure() {
        var failed = new AssertionError("not fatal");
        var result = dmx.recordTry("op", Tags.empty(), () -> { throw failed; });

        assertThat(result).failsWith(AssertionError.class);
        assertThat(result.getCause()).isSameAs(failed);
    }

    @Test
    void recordTry_fatalError_isRethrownEvenWhenClassifierThrows() {
        var failing = DmxMicrometer.of(registry, cause -> {
            throw new IllegalStateException("classifier failed");
        });
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> failing.recordTry("op", Tags.empty(), () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    @Test
    void recordTry_interruptedException_restoresInterruptFlagEvenWhenClassifierThrows() {
        var failing = DmxMicrometer.of(registry, cause -> {
            throw new IllegalStateException("classifier failed");
        });
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> failing.recordTry("op", Tags.empty(), () -> { throw interruption; }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void recordTry_nonFatalFailure_classifierExceptionPropagates() {
        var failing = DmxMicrometer.of(registry, cause -> {
            throw new IllegalStateException("classifier failed");
        });

        assertThatThrownBy(() -> failing.recordTry("op", Tags.empty(), () -> {
            throw new IOException("boom");
        }))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("classifier failed");
    }

    @Test
    void recordResult_fatalError_isRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.recordResult("op", Tags.empty(), () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    // ── recordGuard ────────────────────────────────────────────────────────────

    private static final Guard<String> notBlank = Guard.of(s -> !s.isBlank(), "must not be blank");

    @Test
    void recordGuard_valid_returnsValueAndCountsSuccess() {
        var result = dmx.recordGuard("signup.username", Tags.of("source", "web"), notBlank, "ana");

        assertThat(result).isValid().containsValue("ana");
        assertThat(registry.get("signup.username.count")
            .tags("source", "web", "outcome", "success").counter().count()).isEqualTo(1.0);
        assertThat(registry.find("signup.username.count").tag("outcome", "failure").counter()).isNull();
    }

    @Test
    void recordGuard_invalid_returnsErrorsAndCountsFailure() {
        var result = dmx.recordGuard("signup.username", Tags.empty(), notBlank, " ");

        assertThat(result).isInvalid();
        assertThat(result.getError().toList()).containsExactly("must not be blank");
        assertThat(registry.get("signup.username.count")
            .tag("outcome", "failure").counter().count()).isEqualTo(1.0);
    }

    @Test
    void recordGuard_recordsOnlyTheCounter() {
        dmx.recordGuard("op", Tags.empty(), notBlank, " ");

        assertThat(registry.getMeters())
            .extracting(meter -> meter.getId().getName())
            .containsExactly("op.count");
    }

    @Test
    void recordGuard_throwingGuard_propagatesWithoutCounting() {
        var failure = new IllegalStateException("boom");

        assertThatThrownBy(() -> dmx.recordGuard("op", Tags.empty(), Guard.<String>of(_ -> {
            throw failure;
        }, "unused"), "x")).isSameAs(failure);
        assertThat(registry.getMeters()).isEmpty();
    }

    @Test
    void recordGuard_nullArguments_throwNullPointerException() {
        assertThatThrownBy(() -> dmx.recordGuard(null, Tags.empty(), notBlank, "x"))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("name");
        assertThatThrownBy(() -> dmx.recordGuard("op", null, notBlank, "x"))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("tags");
        assertThatThrownBy(() -> dmx.recordGuard("op", Tags.empty(), null, "x"))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("guard");
    }
}
