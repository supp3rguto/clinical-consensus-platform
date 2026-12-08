package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.InferenceJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface InferenceJobRepository extends JpaRepository<InferenceJob, UUID> {
}