package dmx.fun.observation;

import dmx.fun.Guard;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import java.io.IOException;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import java.util.stream.Stream;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DmxObservationTest {

    private final TestObservationRegistry registry = TestObservationRegistry.create();
    private final DmxObservation dmx = DmxObservation.of(registry);

    // ── null contracts ─────────────────────────────────────────────────────────

    @Test
    void of_nullRegistry_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxObservation.of(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("registry");
    }

    @Test
    void observeTry_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.observeTry(null, () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void observeTry_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.observeTry("op", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("supplier");
    }

    @Test
    void observeResult_nullName_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.observeResult(null, () -> "ok"))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("name");
    }

    @Test
    void observeResult_nullSupplier_throwsNullPointerException() {
        assertThatThrownBy(() -> dmx.observeResult("op", null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("supplier");
    }

    // ── observeTry — success ───────────────────────────────────────────────────

    @Test
    void observeTry_success_returnsSuccessValue() {
        var result = dmx.observeTry("op", () -> "ok");

        assertThat(result)
            .isSuccess()
            .containsValue("ok");
    }

    @Test
    void observeTry_success_createsObservationWithName() {
        dmx.observeTry("payment.charge", () -> "ok");

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("payment.charge");
    }

    @Test
    void observeTry_success_tagsOutcomeSuccess() {
        dmx.observeTry("op", () -> "ok");

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "success");
    }

    @Test
    void observeTry_success_noExceptionKey() {
        dmx.observeTry("op", () -> "ok");

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .doesNotHaveLowCardinalityKeyValueWithKey("exception");
    }

    @Test
    void observeTry_success_stopsObservation() {
        dmx.observeTry("op", () -> "ok");

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasBeenStopped();
    }

    // ── observeTry — failure ───────────────────────────────────────────────────

    @Test
    void observeTry_failure_returnsFailure() {
        var boom = new IOException("boom");
        var result = dmx.observeTry("op", () -> { throw boom; });

        assertThat(result)
            .isFailure();
        assertThat(result.getCause())
            .isSameAs(boom);
    }

    @Test
    void observeTry_failure_tagsOutcomeFailure() {
        dmx.observeTry("op", () -> { throw new IOException("boom"); });

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "failure");
    }

    static Stream<Exception> exceptionTypes() {
        return Stream.of(
            new IOException("boom"),
            new IllegalArgumentException("bad")
        );
    }

    @ParameterizedTest(name = "exception tag uses simple class name: {0}")
    @MethodSource("exceptionTypes")
    void observeTry_failure_exceptionTagUsesSimpleClassName(Exception cause) {
        dmx.observeTry("op", () -> { throw cause; });

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("exception", cause.getClass().getSimpleName());
    }

    @Test
    void observeTry_failure_marksObservationAsError() {
        dmx.observeTry("op", () -> { throw new IOException("boom"); });

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasError();
    }

    @Test
    void observeTry_failure_stopsObservation() {
        dmx.observeTry("op", () -> { throw new IOException("boom"); });

        TestObservationRegistryAssert.assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasBeenStopped();
    }

    // ── observeResult ──────────────────────────────────────────────────────────

    @Test
    void observeResult_success_returnsOk() {
        var result = dmx.observeResult("op", () -> "ok");

        assertThat(result)
            .isOk()
            .containsValue("ok");
    }

    @Test
    void observeResult_failure_returnsErr() {
        var result = dmx.observeResult("op", () -> { throw new IOException("boom"); });

        assertThat(result)
            .isErr();
        assertThat(result.getError())
            .isInstanceOf(IOException.class);
    }

    @Test
    void observeResult_recordsSameSignalsAsObserveTry() {
        dmx.observeResult("op", () -> "ok");

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "success")
            .hasBeenStopped();
    }

    // ── fatal throwables ───────────────────────────────────────────────────────

    @Test
    void observeTry_fatalError_isRethrownAfterRecordingIt() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.observeTry("op", () -> { throw overflow; }))
            .isSameAs(overflow);

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "failure")
            .hasLowCardinalityKeyValue("exception", "StackOverflowError")
            .hasError()
            .hasBeenStopped();
    }

    @Test
    void observeTry_interruptedException_isRethrownWithInterruptFlagSet() {
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> dmx.observeTry("op", () -> { throw interruption; }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // do not leak the flag into other tests
        }
    }

    @Test
    void observeTry_interruptedException_setsInterruptFlagAfterTheHandlersRun() {
        var interruptedOnStop = new AtomicBoolean();
        registry.observationConfig().observationHandler(new ObservationHandler<>() {
            @Override
            public void onStop(Observation.Context context) {
                interruptedOnStop.set(Thread.currentThread().isInterrupted());
            }

            @Override
            public boolean supportsContext(Observation.Context context) {
                return true;
            }
        });
        try {
            assertThatThrownBy(() -> dmx.observeTry("op", () -> { throw new InterruptedException("stop"); }))
                .isInstanceOf(CompletionException.class);
            assertThat(interruptedOnStop).isFalse();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void observeTry_nonFatalError_staysFailure() {
        var failed = new AssertionError("not fatal");
        var result = dmx.observeTry("op", () -> { throw failed; });

        assertThat(result).failsWith(AssertionError.class);
        assertThat(result.getCause()).isSameAs(failed);
    }

    @Test
    void observeTry_fatalError_isRethrownEvenWhenClassifierThrows() {
        var failing = DmxObservation.of(registry, _ -> {
            throw new IllegalStateException("classifier failed");
        });
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> failing.observeTry("op", () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    @Test
    void observeTry_nonFatalFailure_classifierExceptionPropagates() {
        var failing = DmxObservation.of(registry, _ -> {
            throw new IllegalStateException("classifier failed");
        });

        assertThatThrownBy(() -> failing.observeTry("op", () -> { throw new IOException("boom"); }))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage("classifier failed");
    }

    @Test
    void observeResult_fatalError_isRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.observeResult("op", () -> { throw overflow; }))
            .isSameAs(overflow);
    }

    // ── multiple calls ─────────────────────────────────────────────────────────

    @Test
    void observeTry_multipleCalls_eachCreatesOwnObservation() {
        dmx.observeTry("op.a", () -> "a");
        dmx.observeTry("op.b", () -> { throw new IOException(); });

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasNumberOfObservationsEqualTo(2);
    }

    // ── custom exception classifier ────────────────────────────────────────────

    @Test
    void of_withCustomClassifier_usesClassifierForExceptionKey() {
        var customDmx = DmxObservation.of(registry, cause ->
            cause instanceof IOException ? "io" : "other"
        );
        customDmx.observeTry("op", () -> { throw new IOException("boom"); });

        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("exception", "io");
    }

    @Test
    void of_withCustomClassifier_nullClassifier_throwsNullPointerException() {
        assertThatThrownBy(() -> DmxObservation.of(registry, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("exceptionClassifier");
    }

    // ── observeGuard ───────────────────────────────────────────────────────────

    private static final Guard<String> notBlank = Guard.of(s -> !s.isBlank(), "must not be blank");

    @Test
    void observeGuard_valid_returnsValueAndTagsSuccess() {
        var result = dmx.observeGuard("signup.username", notBlank, "ana");

        assertThat(result).isValid().containsValue("ana");
        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("signup.username")
            .that()
            .hasLowCardinalityKeyValue("outcome", "success")
            .hasBeenStopped();
    }

    @Test
    void observeGuard_invalid_tagsFailureWithoutError() {
        var result = dmx.observeGuard("signup.username", notBlank, " ");

        assertThat(result).isInvalid();
        assertThat(result.getError().toList()).containsExactly("must not be blank");
        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("signup.username")
            .that()
            .hasLowCardinalityKeyValue("outcome", "failure")
            .doesNotHaveLowCardinalityKeyValueWithKey("exception")
            .doesNotHaveError()
            .hasBeenStopped();
    }

    @Test
    void observeGuard_throwingGuard_marksErrorAndPropagates() {
        var failure = new IllegalStateException("boom");

        assertThatThrownBy(() -> dmx.observeGuard("op", Guard.<String>of(_ -> { throw failure; }, "unused"), "x"))
            .isSameAs(failure);
        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "failure")
            .hasLowCardinalityKeyValue("exception", "IllegalStateException")
            .hasError(failure)
            .hasBeenStopped();
    }

    @Test
    void observeGuard_fatalError_isRecordedAndRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> dmx.observeGuard("op", Guard.<String>of(_ -> { throw overflow; }, "unused"), "x"))
            .isSameAs(overflow);
        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "failure")
            .hasLowCardinalityKeyValue("exception", "StackOverflowError")
            .hasError(overflow)
            .hasBeenStopped();
    }

    @Test
    void observeGuard_guardReturningNull_isRecordedAsFailure() {
        Guard<String> broken = _ -> null;

        assertThatThrownBy(() -> dmx.observeGuard("op", broken, "x"))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("guard returned null");
        TestObservationRegistryAssert
            .assertThat(registry)
            .hasObservationWithNameEqualTo("op")
            .that()
            .hasLowCardinalityKeyValue("outcome", "failure")
            .hasLowCardinalityKeyValue("exception", "NullPointerException")
            .hasBeenStopped();
    }

    @Test
    void observeGuard_nullArguments_throwNullPointerException() {
        assertThatThrownBy(() -> dmx.observeGuard(null, notBlank, "x"))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("name");
        assertThatThrownBy(() -> dmx.observeGuard("op", null, "x"))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("guard");
    }
}
