package br.ufu.facom.controlplane.repository;

import br.ufu.facom.controlplane.domain.Comment;
import br.ufu.facom.controlplane.domain.CommentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CommentRepository extends JpaRepository<Comment, Long> {
    Optional<Comment> findByExternalCommentId(String externalCommentId);
    List<Comment> findByStatus(CommentStatus status);
}