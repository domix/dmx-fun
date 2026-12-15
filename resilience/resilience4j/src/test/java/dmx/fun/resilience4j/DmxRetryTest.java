package dmx.fun.resilience4j;

import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.CompletionException;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DmxRetryTest {

    private static DmxRetry noRetry() {
        return DmxRetry.of("test", RetryConfig.custom().maxAttempts(1).build());
    }

    private static DmxRetry withRetries(int maxAttempts) {
        return DmxRetry.of("test", RetryConfig.custom().maxAttempts(maxAttempts).build());
    }

    @Test
    void executeTry_success() {
        var result = noRetry().executeTry(() -> "ok");

        assertThat(result).containsValue("ok");
    }

    @Test
    void executeTry_failure_returnsFailure() {
        var boom = new IOException("boom");
        var result = noRetry().executeTry(() -> { throw boom; });

        assertThat(result).failsWith(IOException.class);
        assertThat(result.getCause()).isSameAs(boom);
    }

    @Test
    void executeTry_retriesOnFailure() {
        var attempts = new AtomicInteger(0);
        var result = withRetries(3).executeTry(() -> {
            if (attempts.incrementAndGet() < 3) throw new IOException("not yet");
            return "done";
        });

        assertThat(result).containsValue("done");
        assertThat(attempts.get()).isEqualTo(3);
    }

    @Test
    void executeTry_allAttemptsExhausted_returnsLastFailure() {
        var result = withRetries(2).executeTry(() -> { throw new IOException("always"); });

        assertThat(result).failsWith(IOException.class);
    }

    @Test
    void executeResult_success() {
        var result = noRetry().executeResult(() -> "ok");

        assertThat(result).containsValue("ok");
    }

    @Test
    void executeResult_failure_returnsErr() {
        var result = noRetry().executeResult(() -> { throw new IOException("boom"); });

        assertThat(result).isErr();
        assertThat(result.getError()).isInstanceOf(IOException.class);
    }

    @Test
    void of_wrapsExistingRetry() {
        var retry = Retry.ofDefaults("existing");
        var dmxRetry = DmxRetry.of(retry);

        assertThat(dmxRetry.executeTry(() -> 42)).containsValue(42);
    }

    // ── null contracts ────────────────────────────────────────────────────────────

    @Test
    void of_nullRetry_throwsNullPointerException() {
        assertThrows(NullPointerException.class, () -> DmxRetry.of(null));
    }

    // ── fatal throwables ───────────────────────────────────────────────────────

    @Test
    void executeTry_interruptedException_isRethrownWithInterruptFlagSet() {
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> noRetry().executeTry(() -> {
                throw interruption;
            }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // do not leak the flag into other tests
        }
    }

    @Test
    void executeTry_fatalError_isRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> noRetry().executeTry(() -> {
            throw overflow;
        })).isSameAs(overflow);
    }

    @Test
    void executeResult_fatalError_isRethrown() {
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> noRetry().executeResult(() -> {
            throw overflow;
        })).isSameAs(overflow);
    }

    @Test
    void executeTry_nonFatalError_staysFailure() {
        var failed = new AssertionError("not fatal");
        var result = noRetry().executeTry(() -> {
            throw failed;
        });

        assertThat(result).failsWith(AssertionError.class);
        assertThat(result.getCause()).isSameAs(failed);
    }

    // ── fatal throwables end the retry ─────────────────────────────────────────

    private static DmxRetry withRetries(int maxAttempts, Duration wait) {
        return DmxRetry.of("test",
            RetryConfig.custom().maxAttempts(maxAttempts).waitDuration(wait).build());
    }

    @Test
    void executeTry_interruptedException_isNotRetried() {
        var calls = new AtomicInteger();
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> withRetries(3, Duration.ofSeconds(30)).executeTry(() -> {
                calls.incrementAndGet();
                throw interruption;
            }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);

            assertThat(calls.get()).isEqualTo(1);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted(); // do not leak the flag into other tests
        }
    }

    @Test
    void executeTry_interruptionInCauseChain_isNotRetried() {
        var calls = new AtomicInteger();
        var wrapped = new IllegalStateException("wrapped", new InterruptedException("stop"));
        try {
            assertThatThrownBy(() -> withRetries(3, Duration.ofSeconds(30)).executeTry(() -> {
                calls.incrementAndGet();
                throw wrapped;
            }))
                .isInstanceOf(CompletionException.class)
                .hasCause(wrapped);

            assertThat(calls.get()).isEqualTo(1);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void executeTry_interruptionAfterFailedAttempts_stopsTheRetry() {
        var calls = new AtomicInteger();
        var interruption = new InterruptedException("stop");
        try {
            assertThatThrownBy(() -> withRetries(5, Duration.ofMillis(1)).executeTry(() -> {
                if (calls.incrementAndGet() < 3) {
                    throw new IOException("transient");
                }
                throw interruption;
            }))
                .isInstanceOf(CompletionException.class)
                .hasCause(interruption);

            assertThat(calls.get()).isEqualTo(3);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void executeResult_interruptedException_isNotRetried() {
        var calls = new AtomicInteger();
        try {
            assertThatThrownBy(() -> withRetries(3, Duration.ofSeconds(30)).executeResult(() -> {
                calls.incrementAndGet();
                throw new InterruptedException("stop");
            })).isInstanceOf(CompletionException.class);

            assertThat(calls.get()).isEqualTo(1);
        } finally {
            Thread.interrupted();
        }
    }

    @Test
    void executeTry_fatalError_isNotRetried() {
        var calls = new AtomicInteger();
        var overflow = new StackOverflowError("deep");

        assertThatThrownBy(() -> withRetries(3, Duration.ofSeconds(30)).executeTry(() -> {
            calls.incrementAndGet();
            throw overflow;
        })).isSameAs(overflow);

        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void executeTry_ordinaryException_isStillRetried() {
        var calls = new AtomicInteger();

        var result = withRetries(3, Duration.ofMillis(1)).executeTry(() -> {
            calls.incrementAndGet();
            throw new IOException("boom");
        });

        assertThat(result).failsWith(IOException.class);
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void executeTry_completionExceptionWithoutInterruption_isStillRetried() {
        var calls = new AtomicInteger();

        var result = withRetries(3, Duration.ofMillis(1)).executeTry(() -> {
            calls.incrementAndGet();
            throw new CompletionException(new IOException("boom"));
        });

        assertThat(result).failsWith(CompletionException.class);
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void executeTry_interruptedWhileWaiting_stopsWithLastFailureAndFlagSet() {
        var calls = new AtomicInteger();
        try {
            var result = withRetries(3, Duration.ofSeconds(30)).executeTry(() -> {
                calls.incrementAndGet();
                Thread.currentThread().interrupt(); // the wait that follows is interrupted at once
                throw new IOException("transient");
            });

            assertThat(result).failsWith(IOException.class);
            assertThat(calls.get()).isEqualTo(1);
            assertThat(Thread.currentThread().isInterrupted()).isTrue();
        } finally {
            Thread.interrupted();
        }
    }
}
