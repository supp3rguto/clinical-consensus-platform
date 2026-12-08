package br.ufu.facom.controlplane.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "videos")
public class Video {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "external_video_id", nullable = false, unique = true, length = 64)
    private String externalVideoId;

    @Column(name = "title", nullable = false, length = 255)
    private String title;

    @Column(name = "channel_name", length = 255)
    private String channelName;

    @Column(name = "search_query", length = 255)
    private String searchQuery;

    @Column(name = "view_count_at_capture")
    private Long viewCountAtCapture;

    @Column(name = "selection_criteria", columnDefinition = "TEXT")
    private String selectionCriteria;

    @Column(name = "captured_at", nullable = false, updatable = false)
    private Instant capturedAt;

    protected Video() {
    }

    public Video(
            String externalVideoId,
            String title,
            String channelName,
            String searchQuery,
            Long viewCountAtCapture,
            String selectionCriteria
    ) {
        this.externalVideoId = externalVideoId;
        this.title = title;
        this.channelName = channelName;
        this.searchQuery = searchQuery;
        this.viewCountAtCapture = viewCountAtCapture;
        this.selectionCriteria = selectionCriteria;
        this.capturedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getExternalVideoId() {
        return externalVideoId;
    }

    public String getTitle() {
        return title;
    }

    public String getChannelName() {
        return channelName;
    }

    public String getSearchQuery() {
        return searchQuery;
    }

    public Long getViewCountAtCapture() {
        return viewCountAtCapture;
    }

    public String getSelectionCriteria() {
        return selectionCriteria;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }
}