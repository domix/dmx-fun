package dmx.fun.quarkus;

import dmx.fun.Validated;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TxValidatedTest {

    StubTransactionManager tx;
    TxValidated txValidated;

    @BeforeEach
    void setUp() {
        tx = new StubTransactionManager();
        txValidated = new TxValidated(tx);
    }

    // ── construction ──────────────────────────────────────────────────────────

    @Test
    void constructor_nullTransactionManager_throwsNPE() {
        assertThatThrownBy(() -> new TxValidated(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("transactionManager");
    }

    // ── execute — commit path ─────────────────────────────────────────────────

    @Test
    void execute_valid_commits() {
        var result = txValidated.execute(() -> Validated.valid("value"));

        assertThat(result).isValid().containsValue("value");
        assertThat(tx.beginCount).isEqualTo(1);
        assertThat(tx.commitCount).isEqualTo(1);
        assertThat(tx.rollbackCount).isEqualTo(0);
    }

    // ── execute — rollback path ───────────────────────────────────────────────

    @Test
    void execute_invalid_rollsBack() {
        var result = txValidated.execute(() -> Validated.invalid("domain error"));

        assertThat(result).isInvalid().hasError("domain error");
        assertThat(tx.beginCount).isEqualTo(1);
        assertThat(tx.commitCount).isEqualTo(0);
        assertThat(tx.rollbackCount).isEqualTo(1);
    }

    @Test
    void execute_actionThrows_rollsBackAndRethrows() {
        var boom = new RuntimeException("boom");

        assertThatThrownBy(() -> txValidated.execute(() -> { throw boom; }))
            .isSameAs(boom);

        assertThat(tx.beginCount).isEqualTo(1);
        assertThat(tx.commitCount).isEqualTo(0);
        assertThat(tx.rollbackCount).isEqualTo(1);
    }

    // ── execute — null-argument guards ────────────────────────────────────────

    @Test
    void execute_nullAction_throwsNPE() {
        assertThatThrownBy(() -> txValidated.execute(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("action");
    }

    @Test
    void execute_actionReturnsNull_throwsNPEAndRollsBack() {
        assertThatThrownBy(() -> txValidated.execute(() -> null))
            .isInstanceOf(NullPointerException.class);

        assertThat(tx.rollbackCount).isEqualTo(1);
        assertThat(tx.commitCount).isEqualTo(0);
    }

    // ── CDI proxy no-arg constructor ──────────────────────────────────────────

    @Test
    void noArgConstructor_executeWithValidAction_throwsNPEFromNullExecutor() {
        var proxy = new TxValidated();
        assertThatThrownBy(() -> proxy.execute(() -> Validated.valid("x")))
            .isInstanceOf(NullPointerException.class);
    }

    // ── multiple sequential executions ────────────────────────────────────────

    @Test
    void execute_calledMultipleTimes_eachHasItsOwnTransaction() {
        txValidated.execute(() -> Validated.valid(1));
        txValidated.execute(() -> Validated.invalid("e"));
        txValidated.execute(() -> Validated.valid(2));

        assertThat(tx.beginCount).isEqualTo(3);
        assertThat(tx.commitCount).isEqualTo(2);
        assertThat(tx.rollbackCount).isEqualTo(1);
    }

    // ── executeNew — REQUIRES_NEW semantics ───────────────────────────────────

    @Test
    void executeNew_valid_commitsInner_noOuterToResume() {
        tx.transactionToReturn = null;

        var result = txValidated.executeNew(() -> Validated.valid("inner"));

        assertThat(result).isValid().containsValue("inner");
        assertThat(tx.suspendCount).isEqualTo(1);
        assertThat(tx.beginCount).isEqualTo(1);
        assertThat(tx.commitCount).isEqualTo(1);
        assertThat(tx.rollbackCount).isEqualTo(0);
        assertThat(tx.resumeCount).isEqualTo(0);
    }

    @Test
    void executeNew_invalid_rollsBackInner_resumesOuter() {
        var outer = new StubTransaction();
        tx.transactionToReturn = outer;

        var result = txValidated.executeNew(() -> Validated.invalid("inner error"));

        assertThat(result).isInvalid().hasError("inner error");
        assertThat(tx.suspendCount).isEqualTo(1);
        assertThat(tx.rollbackCount).isEqualTo(1);
        assertThat(tx.commitCount).isEqualTo(0);
        assertThat(tx.resumeCount).isEqualTo(1);
        assertThat(tx.lastResumedTx).isSameAs(outer);
    }

    @Test
    void executeNew_valid_commitsInner_resumesOuter() {
        var outer = new StubTransaction();
        tx.transactionToReturn = outer;

        txValidated.executeNew(() -> Validated.valid("inner"));

        assertThat(tx.commitCount).isEqualTo(1);
        assertThat(tx.rollbackCount).isEqualTo(0);
        assertThat(tx.resumeCount).isEqualTo(1);
        assertThat(tx.lastResumedTx).isSameAs(outer);
    }

    @Test
    void executeNew_nullAction_throwsNPE() {
        assertThatThrownBy(() -> txValidated.executeNew(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("action");
    }
}
