package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.ModelRegistry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ModelRegistryRepository extends JpaRepository<ModelRegistry, Long> {
    Optional<ModelRegistry> findByModelKey(String modelKey);
    List<ModelRegistry> findByModelKeyInAndActiveTrue(Collection<String> modelKeys);
    List<ModelRegistry> findByActiveTrueOrderByFamilyAscDisplayNameAsc();
}