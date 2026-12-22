package dmx.fun.spring;

import dmx.fun.Result;
import dmx.fun.Try;
import dmx.fun.Validated;
import java.io.IOException;
import java.util.concurrent.ExecutionException;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Verifies that {@link DmxTransactionalAspect} does not hide an interruption when it wraps the
 * checked exception of an annotated method, and that the rollback runs before the interrupt flag
 * is restored.
 */
class TransactionalAspectInterruptTest extends AbstractH2AspectTestBase {

    static InterruptibleService service;

    @BeforeAll
    static void startContext() {
        initContext(ServiceConfig.class);
        service = ctx.getBean(InterruptibleService.class);
    }

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted(); // do not leak the flag into other tests
    }

    @Test
    void transactionalResult_restoresInterruptFlagAfterRollback() {
        var interruption = new InterruptedException("stop");
        assertInterruptFlagRestored(() -> service.result(interruption), interruption);
    }

    @Test
    void transactionalTry_restoresInterruptFlagAfterRollback() {
        var interruption = new InterruptedException("stop");
        assertInterruptFlagRestored(() -> service.tryValue(interruption), interruption);
    }

    @Test
    void transactionalValidated_restoresInterruptFlagAfterRollback() {
        var interruption = new InterruptedException("stop");
        assertInterruptFlagRestored(() -> service.validated(interruption), interruption);
    }

    @Test
    void interruptionInCauseChain_restoresInterruptFlagAfterRollback() {
        var wrapped = new ExecutionException(new InterruptedException("stop"));
        assertInterruptFlagRestored(() -> service.result(wrapped), wrapped);
    }

    @Test
    void checkedExceptionWithoutInterruption_leavesInterruptFlagClear() {
        assertThatThrownBy(() -> service.result(new IOException("checked")))
            .isExactlyInstanceOf(RuntimeException.class);

        assertThat(Thread.currentThread().isInterrupted()).isFalse();
    }

    private void assertInterruptFlagRestored(ThrowingCallable call, Exception cause) {
        assertThatThrownBy(call)
            .isExactlyInstanceOf(RuntimeException.class)
            .hasCause(cause);

        assertThat(Thread.interrupted()).isTrue();
        assertThat(primaryRecording.wasRolledBack()).isTrue();
        assertThat(primaryRecording.wasInterruptedOnRollback()).isFalse();
        assertThat(countRows()).isZero();
    }

    interface InterruptibleService {
        Result<Integer, String> result(Exception thrown) throws Exception;
        Try<Integer> tryValue(Exception thrown) throws Exception;
        Validated<String, Integer> validated(Exception thrown) throws Exception;
    }

    static class InterruptibleServiceImpl implements InterruptibleService {
        private final JdbcTemplate jdbc;

        InterruptibleServiceImpl(JdbcTemplate jdbc) {
            this.jdbc = jdbc;
        }

        @Override
        @TransactionalResult
        public Result<Integer, String> result(Exception thrown) throws Exception {
            jdbc.update("INSERT INTO events VALUES (1, 'result')");
            throw thrown;
        }

        @Override
        @TransactionalTry
        public Try<Integer> tryValue(Exception thrown) throws Exception {
            jdbc.update("INSERT INTO events VALUES (1, 'try')");
            throw thrown;
        }

        @Override
        @TransactionalValidated
        public Validated<String, Integer> validated(Exception thrown) throws Exception {
            jdbc.update("INSERT INTO events VALUES (1, 'validated')");
            throw thrown;
        }
    }

    @Configuration
    static class ServiceConfig {
        @Bean
        InterruptibleServiceImpl interruptibleService(JdbcTemplate jdbcTemplate) {
            return new InterruptibleServiceImpl(jdbcTemplate);
        }
    }
}
