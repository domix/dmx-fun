package dmx.fun.assertj;

import dmx.fun.Lazy;
import java.util.Objects;
import java.util.function.Consumer;
import org.jspecify.annotations.NullMarked;

/**
 * AssertJ assertions for {@link Lazy}.
 *
 * <p>{@link #isEvaluated()} and {@link #isNotEvaluated()} only observe the {@code Lazy}. The other
 * assertions evaluate it if it was not evaluated yet, so check {@code isNotEvaluated()} before them.
 *
 * <p>Obtain instances via {@link DmxFunAssertions#assertThat(Lazy)}.
 *
 * @param <T> the type of the lazily evaluated value
 */
@NullMarked
public final class LazyAssert<T> extends AbstractDmxFunAssert<LazyAssert<T>, Lazy<T>> {

    LazyAssert(Lazy<T> actual) {
        super(actual, LazyAssert.class);
    }

    /**
     * Verifies that the {@code Lazy} has already been evaluated, whether it produced a value or
     * failed. Does not evaluate it.
     *
     * @return this assertion for chaining
     */
    public LazyAssert<T> isEvaluated() {
        isNotNull();
        if (!actual.isEvaluated()) {
            throw buildError("Expected Lazy to be evaluated but it was not");
        }
        return this;
    }

    /**
     * Verifies that the {@code Lazy} has not been evaluated yet. Does not evaluate it.
     *
     * @return this assertion for chaining
     */
    public LazyAssert<T> isNotEvaluated() {
        isNotNull();
        if (actual.isEvaluated()) {
            var result = actual.toTry();
            throw result.isSuccess()
                ? buildError("Expected Lazy not to be evaluated but it was, with value <%s>", result.get())
                : buildError("Expected Lazy not to be evaluated but it was, and failed with <%s>",
                    result.getCause());
        }
        return this;
    }

    /**
     * Verifies that the {@code Lazy} produces the given value. Evaluates it if needed.
     *
     * @param expected the expected value
     * @return this assertion for chaining
     */
    public LazyAssert<T> hasValue(T expected) {
        isNotNull();
        var result = actual.toTry();
        if (result.isFailure()) {
            throw buildError("Expected Lazy to have value <%s> but it failed with <%s>",
                expected, result.getCause());
        }
        if (!Objects.equals(result.get(), expected)) {
            throw buildError("Expected Lazy to have value <%s> but had <%s>", expected, result.get());
        }
        return this;
    }

    /**
     * Verifies that the {@code Lazy} produces a value that satisfies the given requirement.
     * Evaluates it if needed.
     *
     * @param requirement a consumer that performs assertions on the value
     * @return this assertion for chaining
     */
    public LazyAssert<T> hasValueSatisfying(Consumer<? super T> requirement) {
        Objects.requireNonNull(requirement, "requirement must not be null");
        isNotNull();
        var result = actual.toTry();
        if (result.isFailure()) {
            throw buildError("Expected Lazy to have a value but it failed with <%s>", result.getCause());
        }
        requirement.accept(result.get());
        return this;
    }

    /**
     * Verifies that evaluating the {@code Lazy} fails with an exception of the given type (or a
     * subtype). Evaluates it if needed.
     *
     * <p>A {@code Lazy} made with {@link Lazy#fromFuture} holds a checked exception wrapped in a
     * {@link RuntimeException}, so that is the type to expect there.
     *
     * @param exceptionType the expected exception type
     * @return this assertion for chaining
     */
    public LazyAssert<T> failsWith(Class<? extends Throwable> exceptionType) {
        Objects.requireNonNull(exceptionType, "exceptionType must not be null");
        isNotNull();
        var result = actual.toTry();
        if (result.isSuccess()) {
            throw buildError("Expected Lazy to fail with <%s> but had value <%s>",
                exceptionType.getName(), result.get());
        }
        if (!exceptionType.isInstance(result.getCause())) {
            throw buildError("Expected Lazy to fail with <%s> but failed with <%s>",
                exceptionType.getName(), result.getCause().getClass().getName());
        }
        return this;
    }
}
