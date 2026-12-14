package org.humez.phaire.console.domain.hitl.model;

import org.humez.phaire.console.domain.shared.DomainException;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.*;

class HitlRequestTest {

    private HitlRequest pending() {
        return new HitlRequest(
                HitlRequestId.generate(),
                "agents", "demo-agent",
                "admin__purge", "{}",
                Instant.now(), Instant.now().plusSeconds(600),
                null, null, null);
    }

    @Test
    void startsAsPending() {
        assertThat(pending().getStatus()).isEqualTo(HitlStatus.PENDING);
    }

    @Test
    void approve_transitionsToApproved() {
        HitlRequest r = pending();
        r.approve("operator");
        assertThat(r.getStatus()).isEqualTo(HitlStatus.APPROVED);
        assertThat(r.getDecidedBy()).isEqualTo("operator");
        assertThat(r.getDecidedAt()).isNotNull();
        assertThat(r.getRejectReason()).isNull();
    }

    @Test
    void reject_transitionsToRejected() {
        HitlRequest r = pending();
        r.reject("operator", "too risky");
        assertThat(r.getStatus()).isEqualTo(HitlStatus.REJECTED);
        assertThat(r.getDecidedBy()).isEqualTo("operator");
        assertThat(r.getRejectReason()).isEqualTo("too risky");
        assertThat(r.getDecidedAt()).isNotNull();
    }

    @Test
    void expire_onPending_transitionsToExpired() {
        HitlRequest r = pending();
        r.expire();
        assertThat(r.getStatus()).isEqualTo(HitlStatus.EXPIRED);
        assertThat(r.getDecidedAt()).isNotNull();
    }

    @Test
    void expire_onAlreadyDecided_isNoOp() {
        HitlRequest r = pending();
        r.approve("operator");
        r.expire();
        assertThat(r.getStatus()).isEqualTo(HitlStatus.APPROVED);
    }

    @Test
    void approve_onApprovedRequest_throwsAlreadyDecided() {
        HitlRequest r = pending();
        r.approve("operator");
        assertThatThrownBy(() -> r.approve("operator2"))
                .isInstanceOf(DomainException.class)
                .hasFieldOrPropertyWithValue("code", "hitl.already-decided")
                .hasMessageContaining("APPROVED");
    }

    @Test
    void reject_onApprovedRequest_throwsAlreadyDecided() {
        HitlRequest r = pending();
        r.approve("operator");
        assertThatThrownBy(() -> r.reject("operator2", "reason"))
                .isInstanceOf(DomainException.class)
                .hasFieldOrPropertyWithValue("code", "hitl.already-decided");
    }

    @Test
    void approve_onRejectedRequest_throwsAlreadyDecided() {
        HitlRequest r = pending();
        r.reject("operator", "no");
        assertThatThrownBy(() -> r.approve("operator2"))
                .isInstanceOf(DomainException.class)
                .hasFieldOrPropertyWithValue("code", "hitl.already-decided");
    }
}
