package dmx.fun.resilience4j;

import dmx.fun.NonFatal;
import org.jspecify.annotations.NullMarked;

/**
 * Shared unwrap helper for the {@code executeResultTyped} bridges, which rethrow a checked
 * exception from the call as an unchecked one.
 */
@NullMarked
final class Unchecked {

    private Unchecked() {
    }

    /**
     * Wraps a checked throwable in a {@link RuntimeException}. If the throwable — or one
     * reachable through its cause chain — is an {@link InterruptedException}, the current
     * thread's interrupt flag is restored first, so the wrap does not hide the interruption
     * from cooperative-shutdown checks further up the stack.
     *
     * @param throwable the checked throwable to wrap
     * @return a {@code RuntimeException} whose cause is {@code throwable}
     */
    static RuntimeException wrap(Throwable throwable) {
        NonFatal.restoreInterruptIfPresent(throwable);
        return new RuntimeException(throwable);
    }
}
