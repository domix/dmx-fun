package dmx.fun.tracing;

import io.micrometer.tracing.test.simple.SimpleSpan;
import io.micrometer.tracing.test.simple.SimpleTracer;
import java.io.IOException;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DmxTracingTest {

    private final SimpleTracer tracer = new SimpleTracer();
    private final DmxTracing dmx = DmxTracing.of(tracer);

    // ── null contracts ─────────────────────────────────────────────────────────

    @Test
    void of_nullTracer_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxTracing.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("tracer");
    }

    @Test
    void traceTry_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.traceTry(null, () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void traceTry_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.traceTry("op", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("supplier");
    }

    @Test
    void traceResult_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.traceResult(null, () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void traceResult_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.traceResult("op", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("supplier");
    }

    // ── traceTry — success ─────────────────────────────────────────────────────

    @Test
    void traceTry_success_returnsSuccessValue() {
        var result = dmx.traceTry("op", () -> "ok");

        assertThat(result)
            .isSuccess()
            .containsValue("ok");
    }

    @Test
    void traceTry_success_createsSpanWithName() {
        dmx.traceTry("payment.charge", () -> "ok");

        assertThat(finishedSpan().getName())
            .isEqualTo("payment.charge");
    }

    @Test
    void traceTry_success_tagsOutcomeSuccess() {
        dmx.traceTry("op", () -> "ok");

        assertThat(finishedSpan().getTags())
            .containsEntry("outcome", "success");
    }

    @Test
    void traceTry_success_noExceptionTag() {
        dmx.traceTry("op", () -> "ok");

        assertThat(finishedSpan().getTags())
            .doesNotContainKey("exception");
    }

    @Test
    void traceTry_success_noError() {
        dmx.traceTry("op", () -> "ok");

        assertThat(finishedSpan().getError())
            .isNull();
    }

    @Test
    void traceTry_success_endsSpan() {
        dmx.traceTry("op", () -> "ok");

        assertThat(tracer.getSpans())
            .hasSize(1);
    }

    // ── traceTry — failure ─────────────────────────────────────────────────────

    @Test
    void traceTry_failure_returnsFailure() {
        var boom = new IOException("boom");
        var result = dmx.traceTry("op", () -> { throw boom; });

        assertThat(result)
            .isFailure();
        assertThat(result.getCause())
            .isSameAs(boom);
    }

    @Test
    void traceTry_failure_tagsOutcomeFailure() {
        dmx.traceTry("op", () -> { throw new IOException("boom"); });

        assertThat(finishedSpan().getTags())
            .containsEntry("outcome", "failure");
    }

    @Test
    void traceTry_failure_tagsExceptionSimpleClassName() {
        dmx.traceTry("op", () -> { throw new IOException("boom"); });

        assertThat(finishedSpan().getTags())
            .containsEntry("exception", "IOException");
    }

    @Test
    void traceTry_failure_marksSpanAsError() {
        var boom = new IOException("boom");
        dmx.traceTry("op", () -> { throw boom; });

        assertThat(finishedSpan().getError())
            .isSameAs(boom);
    }

    @Test
    void traceTry_failure_endsSpan() {
        dmx.traceTry("op", () -> { throw new IOException("boom"); });

        assertThat(tracer.getSpans())
            .hasSize(1);
    }

    @Test
    void traceTry_failure_exceptionTagUsesSimpleClassName() {
        dmx.traceTry("op", () -> { throw new IllegalArgumentException("bad"); });

        assertThat(finishedSpan().getTags())
            .containsEntry("exception", "IllegalArgumentException");
    }

    @Test
    void of_withCustomClassifier_usesClassifierForExceptionTag() {
        var customDmx = DmxTracing.of(tracer, cause ->
            cause instanceof IOException ? "io" : "other"
        );
        customDmx.traceTry("op", () -> { throw new IOException("boom"); });

        assertThat(tracer.getSpans().peekFirst().getTags())
            .containsEntry("exception", "io");
    }

    @Test
    void of_withCustomClassifier_nullClassifier_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxTracing.of(tracer, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("exceptionClassifier");
    }

    // ── traceResult ────────────────────────────────────────────────────────────

    @Test
    void traceResult_success_returnsOk() {
        var result = dmx.traceResult("op", () -> "ok");

        assertThat(result)
            .isOk()
            .containsValue("ok");
    }

    @Test
    void traceResult_failure_returnsErr() {
        var result = dmx.traceResult("op", () -> { throw new IOException("boom"); });

        assertThat(result)
            .isErr();
        assertThat(result.getError())
            .isInstanceOf(IOException.class);
    }

    @Test
    void traceResult_recordsSameSpanAsTraceTry() {
        dmx.traceResult("op", () -> "ok");

        assertThat(finishedSpan().getTags())
            .containsEntry("outcome", "success");
    }

    // ── fatal throwables ───────────────────────────────────────────────────────

    @Test
    void traceTry_fatalError_isRethrownAfterRecordingIt() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.traceTry("op", () -> { throw overflow; }))
            .isSameAs(overflow);

        assertThat(finishedSpan().getTags())
            .containsEntry("outcome", "failure")
            .containsEntry("exception", "StackOverflowError");
        assertThat(finishedSpan().getError()).isSameAs(overflow);
        assertThat(finishedSpan().getEndTimestamp()).isNotNull();
    }

    @Test
    void traceTry_interruptedException_isRethrownWithInterruptFlagSet() {
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> dmx.traceTry("op", () -> { throw interruption; }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // do not leak the flag into other tests
        }
    }

    @Test
    void traceTry_nonFatalError_staysFailure() {
        var failed = new AssertionError("not fatal");
        var result = dmx.traceTry("op", () -> { throw failed; });

        assertThat(result).failsWith(AssertionError.class);
        assertThat(result.getCause()).isSameAs(failed);
    }

    @Test
    void traceTry_fatalError_isRethrownEvenWhenClassifierThrows() {
        var failing = DmxTracing.of(tracer, _ -> {
            throw new IllegalStateException("classifier failed");
        });
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> failing.traceTry("op", () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    @Test
    void traceTry_nonFatalFailure_classifierExceptionPropagates() {
        var failing = DmxTracing.of(tracer, _ -> {
            throw new IllegalStateException("classifier failed");
        });

        assertThatThrownBy(() -> failing.traceTry("op", () -> { throw new IOException("boom"); }))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("classifier failed");
    }

    @Test
    void traceResult_fatalError_isRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.traceResult("op", () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    // ── multiple calls ─────────────────────────────────────────────────────────

    @Test
    void traceTry_multipleCalls_eachCreatesOwnSpan() {
        dmx.traceTry("op.a", () -> "a");
        dmx.traceTry("op.b", () -> { throw new IOException(); });

        assertThat(tracer.getSpans())
            .hasSize(2);
    }

    // ── helper ─────────────────────────────────────────────────────────────────

    private SimpleSpan finishedSpan() {
        return tracer.getSpans().peekFirst();
    }
}
