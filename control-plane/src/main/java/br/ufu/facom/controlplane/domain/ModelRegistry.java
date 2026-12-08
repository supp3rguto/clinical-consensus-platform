package br.ufu.facom.controlplane.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Entity
@Table(name = "models")
@EntityListeners(AuditingEntityListener.class)
public class ModelRegistry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "model_key", nullable = false, unique = true, length = 100)
    private String modelKey;

    @Column(name = "display_name", nullable = false, length = 150)
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(name = "family", nullable = false, length = 32)
    private ModelFamily family;

    @Column(name = "provider", nullable = false, length = 64)
    private String provider;

    @Column(name = "version", nullable = false, length = 64)
    private String version;

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "metadata", nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> metadata = new HashMap<>();

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ModelRegistry() {
    }

    public ModelRegistry(
            String modelKey,
            String displayName,
            ModelFamily family,
            String provider,
            String version,
            Map<String, Object> metadata
    ) {
        this.modelKey = modelKey;
        this.displayName = displayName;
        this.family = family;
        this.provider = provider;
        this.version = version;
        this.active = true;
        this.metadata = metadata != null ? new HashMap<>(metadata) : new HashMap<>();
    }

    public Long getId() {
        return id;
    }

    public String getModelKey() {
        return modelKey;
    }

    public String getDisplayName() {
        return displayName;
    }

    public ModelFamily getFamily() {
        return family;
    }

    public String getProvider() {
        return provider;
    }

    public String getVersion() {
        return version;
    }

    public boolean isActive() {
        return active;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}