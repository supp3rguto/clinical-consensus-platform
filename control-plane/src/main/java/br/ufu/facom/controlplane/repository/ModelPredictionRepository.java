package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.ModelPrediction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query("""
            SELECT p
            FROM ModelPrediction p
            JOIN FETCH p.comment c
            JOIN FETCH c.video v
            JOIN FETCH p.model m
            WHERE m.modelKey IN :modelKeys
            ORDER BY c.id ASC, p.createdAt DESC, p.id DESC
            """)
    List<ModelPrediction> findDetailedByModelKeys(@Param("modelKeys") Collection<String> modelKeys);
}