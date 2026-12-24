package dmx.fun.assertj;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dmx.fun.Lazy;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

class LazyAssertTest {

    private static Lazy<String> failing() {
        return Lazy.of(() -> {
            throw new IllegalStateException("boom");
        });
    }

    private static <T> Lazy<T> evaluated(Lazy<T> lazy) {
        lazy.toTry();
        return lazy;
    }

    @Test
    void isEvaluated_shouldPass_whenEvaluated() {
        assertThat(evaluated(Lazy.of(() -> "a"))).isEvaluated();
        assertThat(evaluated(failing())).isEvaluated();
    }

    @Test
    void isEvaluated_shouldFail_withoutEvaluating() {
        var lazy = Lazy.of(() -> "a");
        assertThatThrownBy(() -> assertThat(lazy).isEvaluated())
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy to be evaluated but it was not");
        Assertions.assertThat(lazy.isEvaluated()).isFalse();
    }

    @Test
    void isNotEvaluated_shouldPass_withoutEvaluating() {
        var lazy = Lazy.of(() -> "a");
        assertThat(lazy).isNotEvaluated();
        Assertions.assertThat(lazy.isEvaluated()).isFalse();
    }

    @Test
    void isNotEvaluated_shouldFail_whenEvaluatedToAValue() {
        assertThatThrownBy(() -> assertThat(evaluated(Lazy.of(() -> "a"))).isNotEvaluated())
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy not to be evaluated but it was, with value <a>");
    }

    @Test
    void isNotEvaluated_shouldFail_whenEvaluationFailed() {
        assertThatThrownBy(() -> assertThat(evaluated(failing())).isNotEvaluated())
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("failed with <java.lang.IllegalStateException: boom>");
    }

    @Test
    void hasValue_shouldPass_andEvaluate_whenValueMatches() {
        var lazy = Lazy.of(() -> "a");
        assertThat(lazy).hasValue("a");
        Assertions.assertThat(lazy.isEvaluated()).isTrue();
    }

    @Test
    void hasValue_shouldFail_whenValueDiffers() {
        assertThatThrownBy(() -> assertThat(Lazy.of(() -> "a")).hasValue("z"))
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy to have value <z> but had <a>");
    }

    @Test
    void hasValue_shouldFail_whenTheSupplierThrows() {
        assertThatThrownBy(() -> assertThat(failing()).hasValue("a"))
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy to have value <a> but it failed with "
                + "<java.lang.IllegalStateException: boom>");
    }

    @Test
    void hasValueSatisfying_shouldPass_whenRequirementIsMet() {
        assertThat(Lazy.of(() -> "abc"))
            .hasValueSatisfying(v -> Assertions.assertThat(v).startsWith("a"));
    }

    @Test
    void hasValueSatisfying_shouldFail_whenRequirementIsNotMet() {
        assertThatThrownBy(() -> assertThat(Lazy.of(() -> "abc"))
            .hasValueSatisfying(v -> Assertions.assertThat(v).startsWith("z")))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("abc");
    }

    @Test
    void hasValueSatisfying_shouldFail_whenTheSupplierThrows() {
        assertThatThrownBy(() -> assertThat(failing()).hasValueSatisfying(v -> { }))
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy to have a value but it failed with "
                + "<java.lang.IllegalStateException: boom>");
    }

    @Test
    void hasValueSatisfying_shouldThrow_whenRequirementIsNull() {
        assertThatThrownBy(() -> assertThat(Lazy.of(() -> "a")).hasValueSatisfying(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("requirement must not be null");
    }

    @Test
    void failsWith_shouldPass_whenTheExceptionIsOfTheTypeOrASubtype() {
        assertThat(failing()).failsWith(IllegalStateException.class).failsWith(RuntimeException.class);
    }

    @Test
    void failsWith_shouldSeeTheWrapper_whenAFutureFailsWithACheckedException() {
        Lazy<String> lazy = Lazy.fromFuture(CompletableFuture.failedFuture(new IOException("io")));
        assertThat(lazy).failsWith(RuntimeException.class);
        assertThatThrownBy(() -> assertThat(lazy).failsWith(IOException.class))
            .isInstanceOf(AssertionError.class);
    }

    @Test
    void failsWith_shouldFail_whenAnotherExceptionIsThrown() {
        assertThatThrownBy(() -> assertThat(failing()).failsWith(IOException.class))
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy to fail with <java.io.IOException> but failed with "
                + "<java.lang.IllegalStateException>");
    }

    @Test
    void failsWith_shouldFail_whenThereIsAValue() {
        assertThatThrownBy(() -> assertThat(Lazy.of(() -> "a")).failsWith(IOException.class))
            .isInstanceOf(AssertionError.class)
            .hasMessage("Expected Lazy to fail with <java.io.IOException> but had value <a>");
    }

    @Test
    void failsWith_shouldThrow_whenTypeIsNull() {
        assertThatThrownBy(() -> assertThat(failing()).failsWith(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("exceptionType must not be null");
    }

    @Test
    void isFluent_shouldChain_andEvaluateOnce() {
        var calls = new AtomicInteger();
        assertThat(Lazy.of(calls::incrementAndGet))
            .isNotEvaluated()
            .hasValue(1)
            .isEvaluated()
            .hasValueSatisfying(v -> Assertions.assertThat(v).isPositive())
            .hasValue(1);
        Assertions.assertThat(calls).hasValue(1);
    }

    @Test
    void hasValue_shouldIncludeDescription_inFailureMessage() {
        assertThatThrownBy(() -> assertThat(Lazy.of(() -> "a")).as("my lazy").hasValue("z"))
            .isInstanceOf(AssertionError.class)
            .hasMessageContaining("[my lazy]");
    }

    @Test
    void everyAssertion_shouldFail_whenActualIsNull() {
        Lazy<String> none = null;
        assertThatThrownBy(() -> assertThat(none).isNotEvaluated()).isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> assertThat(none).hasValue("a")).isInstanceOf(AssertionError.class);
        assertThatThrownBy(() -> assertThat(none).failsWith(IOException.class))
            .isInstanceOf(AssertionError.class);
    }
}
