package br.ufu.facom.controlplane.domain;

import br.ufu.facom.controlplane.exception.InvalidStateTransitionException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CommentStateMachineTest {

    private Video video;

    @BeforeEach
    void setUp() {
        video = new Video(
                "vid-001",
                "Mental Health Documentary",
                "Channel A",
                "relato depressao",
                120000L,
                "PT-BR documentary with >= 100 comments"
        );
    }

    @Test
    void shouldRejectArbitrationWhenCommentIsPendingInference() {
        Comment comment = new Comment("c-001", video, "Sample comment text");

        assertThat(comment.getStatus()).isEqualTo(CommentStatus.PENDING_INFERENCE);
        assertThatThrownBy(() -> comment.arbitrate(RiskLabel.IDEATION, "dr.fabiola", "Initial review"))
                .isInstanceOf(InvalidStateTransitionException.class)
                .hasMessageContaining("PENDING_INFERENCE");
    }

    @Test
    void shouldTransitionFromEvaluatedToArbitratedAndEmitAuditLog() {
        Comment comment = new Comment("c-002", video, "Sample comment text");
        comment.markEvaluated();

        ClinicalAuditLog log = comment.arbitrate(
                RiskLabel.INDICATOR,
                "dr.fabiola",
                "Resilience report without active ideation"
        );

        assertThat(comment.getStatus()).isEqualTo(CommentStatus.ARBITRATED);
        assertThat(comment.getGroundTruthLabel()).isEqualTo(RiskLabel.INDICATOR);
        assertThat(log.getPreviousStatus()).isEqualTo(CommentStatus.EVALUATED);
        assertThat(log.getPreviousLabel()).isNull();
        assertThat(log.getAssignedLabel()).isEqualTo(RiskLabel.INDICATOR);
        assertThat(log.getReviewerId()).isEqualTo("dr.fabiola");
    }

    @Test
    void shouldKeepPreviousLabelOnReArbitrationAndIgnoreDowngradeOnNewInference() {
        Comment comment = new Comment("c-003", video, "Sample comment text");
        comment.markEvaluated();
        comment.arbitrate(RiskLabel.INDICATOR, "dr.fabiola", "First pass");

        // Late prediction from a newly added model must not downgrade ARBITRATED status
        comment.markEvaluated();
        assertThat(comment.getStatus()).isEqualTo(CommentStatus.ARBITRATED);

        ClinicalAuditLog revisionLog = comment.arbitrate(
                RiskLabel.IDEATION,
                "dr.fabiola",
                "Revised after full thread context"
        );

        assertThat(comment.getGroundTruthLabel()).isEqualTo(RiskLabel.IDEATION);
        assertThat(revisionLog.getPreviousStatus()).isEqualTo(CommentStatus.ARBITRATED);
        assertThat(revisionLog.getPreviousLabel()).isEqualTo(RiskLabel.INDICATOR);
        assertThat(revisionLog.getAssignedLabel()).isEqualTo(RiskLabel.IDEATION);
    }

    @Test
    void shouldRejectBlankReviewerId() {
        Comment comment = new Comment("c-004", video, "Sample comment text");
        comment.markEvaluated();

        assertThatThrownBy(() -> comment.arbitrate(RiskLabel.BEHAVIOR, "   ", null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("reviewerId");
    }
}