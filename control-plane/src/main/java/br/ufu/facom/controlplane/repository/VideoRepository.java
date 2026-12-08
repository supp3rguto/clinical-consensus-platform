package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.Video;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VideoRepository extends JpaRepository<Video, Long> {
    Optional<Video> findByExternalVideoId(String externalVideoId);
}