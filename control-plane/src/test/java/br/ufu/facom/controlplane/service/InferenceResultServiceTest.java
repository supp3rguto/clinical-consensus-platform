package br.ufu.facom.controlplane.service;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.CommentStatus;
import br.ufu.facom.controlplane.domain.ExecutionStatus;
import br.ufu.facom.controlplane.domain.InferenceJob;
import br.ufu.facom.controlplane.domain.JobStatus;
import br.ufu.facom.controlplane.domain.ModelFamily;
import br.ufu.facom.controlplane.domain.ModelPrediction;
import br.ufu.facom.controlplane.domain.ModelRegistry;
import br.ufu.facom.controlplane.domain.RiskLabel;
import br.ufu.facom.controlplane.domain.Video;
import br.ufu.facom.controlplane.messaging.InferenceCompletedEvent;
import br.ufu.facom.controlplane.messaging.InferenceFailedEvent;
import br.ufu.facom.controlplane.repository.CommentRepository;
import br.ufu.facom.controlplane.repository.InferenceJobRepository;
import br.ufu.facom.controlplane.repository.ModelPredictionRepository;
import br.ufu.facom.controlplane.repository.ModelRegistryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InferenceResultServiceTest {

    @Mock
    private CommentRepository commentRepository;
    @Mock
    private ModelRegistryRepository modelRegistryRepository;
    @Mock
    private ModelPredictionRepository predictionRepository;
    @Mock
    private InferenceJobRepository jobRepository;

    private InferenceResultService service;
    private Comment comment;
    private ModelRegistry tfidfModel;
    private ModelRegistry llamaModel;

    @BeforeEach
    void setUp() {
        service = new InferenceResultService(
                commentRepository,
                modelRegistryRepository,
                predictionRepository,
                jobRepository
        );

        Video video = new Video("v1", "Doc", "Ch", "q", 1000L, "criteria");
        comment = new Comment("c-2", video, "Comment text");
        ReflectionTestUtils.setField(comment, "id", 2L);

        tfidfModel = new ModelRegistry("tfidf-xgboost", "TF-IDF + XGBoost", ModelFamily.CLASSICAL_ML, "scikit-learn", "v1", Map.of());
        ReflectionTestUtils.setField(tfidfModel, "id", 4L);

        llamaModel = new ModelRegistry("llama3.2:1b", "Llama 3.2", ModelFamily.LLM_LOCAL, "ollama", "v1", Map.of());
        ReflectionTestUtils.setField(llamaModel, "id", 3L);
    }

    @Test
    void shouldPersistSuccessMarkCommentEvaluatedAndTrackPartialFailure() {
        UUID jobId = UUID.randomUUID();
        InferenceJob job = new InferenceJob(jobId, List.of("tfidf-xgboost", "llama3.2:1b"), "v1", 2);

        when(commentRepository.findById(2L)).thenReturn(Optional.of(comment));
        when(modelRegistryRepository.findByModelKey("tfidf-xgboost")).thenReturn(Optional.of(tfidfModel));
        when(modelRegistryRepository.findByModelKey("llama3.2:1b")).thenReturn(Optional.of(llamaModel));
        when(predictionRepository.findByCommentIdAndModelIdAndPipelineVersion(2L, 4L, "v1")).thenReturn(Optional.empty());
        when(predictionRepository.findByCommentIdAndModelIdAndPipelineVersion(2L, 3L, "v1")).thenReturn(Optional.empty());
        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));

        service.handleCompleted(new InferenceCompletedEvent(
                jobId, 2L, "tfidf-xgboost", "v1", RiskLabel.IDEATION, 0.72, null,
                Map.of("top_tfidf_terms", Map.of("sumir", 0.49)), 8, Instant.now()
        ));

        assertThat(comment.getStatus()).isEqualTo(CommentStatus.EVALUATED);
        assertThat(job.getStatus()).isEqualTo(JobStatus.RUNNING);
        assertThat(job.getCompletedPredictions()).isEqualTo(1);

        service.handleFailed(new InferenceFailedEvent(
                jobId, 2L, "llama3.2:1b", "v1", ExecutionStatus.TIMEOUT,
                10000, "MODEL_TIMEOUT", "Ollama timeout", Instant.now()
        ));

        assertThat(job.getStatus()).isEqualTo(JobStatus.PARTIAL_FAILURE);
        assertThat(job.getFailedPredictions()).isEqualTo(1);
        assertThat(job.getCompletedAt()).isNotNull();
    }

    @Test
    void shouldSkipDuplicateCompletedEventIdempotently() {
        UUID jobId = UUID.randomUUID();
        ModelPrediction existing = ModelPrediction.success(
                comment, tfidfModel, null, "v1", RiskLabel.INDICATOR, 0.8, null, Map.of(), 5
        );

        when(commentRepository.findById(2L)).thenReturn(Optional.of(comment));
        when(modelRegistryRepository.findByModelKey("tfidf-xgboost")).thenReturn(Optional.of(tfidfModel));
        when(predictionRepository.findByCommentIdAndModelIdAndPipelineVersion(2L, 4L, "v1"))
                .thenReturn(Optional.of(existing));

        service.handleCompleted(new InferenceCompletedEvent(
                jobId, 2L, "tfidf-xgboost", "v1", RiskLabel.INDICATOR, 0.8, null, Map.of(), 5, Instant.now()
        ));

        verify(predictionRepository, never()).save(any());
        verify(jobRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void shouldKeepCommentPendingWhenOnlyFailureIsRecorded() {
        UUID jobId = UUID.randomUUID();
        InferenceJob job = new InferenceJob(jobId, List.of("llama3.2:1b"), "v1", 1);

        when(commentRepository.findById(2L)).thenReturn(Optional.of(comment));
        when(modelRegistryRepository.findByModelKey("llama3.2:1b")).thenReturn(Optional.of(llamaModel));
        when(predictionRepository.findByCommentIdAndModelIdAndPipelineVersion(2L, 3L, "v1"))
                .thenReturn(Optional.empty());
        when(jobRepository.findByIdForUpdate(jobId)).thenReturn(Optional.of(job));

        service.handleFailed(new InferenceFailedEvent(
                jobId, 2L, "llama3.2:1b", "v1", ExecutionStatus.ERROR,
                500, "OLLAMA_UNAVAILABLE", "Connection refused", Instant.now()
        ));

        assertThat(comment.getStatus()).isEqualTo(CommentStatus.PENDING_INFERENCE);
        assertThat(job.getStatus()).isEqualTo(JobStatus.FAILED);
    }
}