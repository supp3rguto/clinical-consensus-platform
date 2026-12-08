package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.ModelPrediction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ModelPredictionRepository extends JpaRepository<ModelPrediction, Long> {
    Optional<ModelPrediction> findByCommentIdAndModelIdAndPipelineVersion(
            Long commentId,
            Long modelId,
            String pipelineVersion
    );

    List<ModelPrediction> findByCommentId(Long commentId);

    List<ModelPrediction> findByModelModelKeyIn(Collection<String> modelKeys);
}