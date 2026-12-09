package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.InferenceJob;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface InferenceJobRepository extends JpaRepository<InferenceJob, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT j FROM InferenceJob j WHERE j.id = :id")
    Optional<InferenceJob> findByIdForUpdate(@Param("id") UUID id);

    List<InferenceJob> findAllByOrderByCreatedAtDesc();
}