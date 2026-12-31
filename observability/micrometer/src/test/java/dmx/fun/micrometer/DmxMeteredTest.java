package dmx.fun.micrometer;

import dmx.fun.Guard;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Tags;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DmxMeteredTest {

    private final MeterRegistry registry = new SimpleMeterRegistry();

    // ── null contracts ─────────────────────────────────────────────────────────

    @Test
    void of_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxMetered.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void tags_nullTags_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxMetered.of("op").tags(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("tags");
    }

    @Test
    void registry_nullRegistry_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxMetered.of("op").registry(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("registry");
    }

    // ── recordTry ──────────────────────────────────────────────────────────────

    @Test
    void recordTry_success_returnsSuccessValue() {
        var result = DmxMetered.of("op")
            .registry(registry)
            .recordTry(() -> "ok");

        assertThat(result).containsValue("ok");
    }

    @Test
    void recordTry_failure_returnsFailure() {
        var result = DmxMetered.of("op")
            .registry(registry)
            .recordTry(() -> { throw new IOException("boom"); });

        assertThat(result).failsWith(IOException.class);
    }

    @Test
    void recordTry_recordsMetrics() {
        DmxMetered.of("op")
            .tags(Tags.of("service", "payments"))
            .registry(registry)
            .recordTry(() -> "ok");

        var counter = registry.get("op.count")
            .tags("service", "payments", "outcome", "success")
            .counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void recordResult_success_returnsOk() {
        var result = DmxMetered.of("op")
            .registry(registry)
            .recordResult(() -> "ok");

        assertThat(result).containsValue("ok");
    }

    @Test
    void recordResult_failure_returnsErr() {
        var result = DmxMetered.of("op")
            .registry(registry)
            .recordResult(() -> { throw new IOException("boom"); });

        assertThat(result).isErr();
    }

    @Test
    void recordTry_withoutRegistry_throwsIllegalState() {
        assertThatThrownBy(() ->
            DmxMetered.of("op").recordTry(() -> "ok")
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recordResult_withoutRegistry_throwsIllegalState() {
        assertThatThrownBy(() ->
            DmxMetered.of("op").recordResult(() -> "ok")
        ).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void tags_defaultsToEmpty() {
        DmxMetered.of("op").registry(registry).recordTry(() -> "ok");

        var counter = registry.get("op.count").tag("outcome", "success").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void exceptionClassifier_customClassifier_usedForExceptionTag() {
        DmxMetered.of("op")
            .registry(registry)
            .exceptionClassifier(cause -> cause instanceof IOException ? "io" : "other")
            .recordTry(() -> { throw new IOException("boom"); });

        var counter = registry.get("op.failure").tag("exception", "io").counter();
        assertThat(counter.count()).isEqualTo(1.0);
    }

    @Test
    void exceptionClassifier_nullClassifier_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxMetered.of("op").exceptionClassifier(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("exceptionClassifier");
    }

    // ── recordGuard ────────────────────────────────────────────────────────────

    @Test
    void recordGuard_recordsNameAndTags() {
        var result = DmxMetered.of("op")
            .tags(Tags.of("service", "payments"))
            .registry(registry)
            .recordGuard(Guard.<Integer>of(n -> n > 0, "must be positive"), -1);

        assertThat(result).isInvalid();
        assertThat(registry.get("op.count")
            .tags("service", "payments", "outcome", "failure").counter().count()).isEqualTo(1.0);
    }

    @Test
    void recordGuard_withoutRegistry_throwsIllegalState() {
        assertThatThrownBy(() ->
            DmxMetered.of("op").recordGuard(Guard.<Integer>of(n -> n > 0, "must be positive"), 1)
        ).isInstanceOf(IllegalStateException.class);
    }
}
