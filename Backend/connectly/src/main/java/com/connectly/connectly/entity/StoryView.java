package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "story_views", uniqueConstraints = @UniqueConstraint(name = "uk_story_view", columnNames = {"story_id", "viewer_id"}))
public class StoryView {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "story_id", nullable = false) private Long storyId;
    @Column(name = "viewer_id", nullable = false) private Long viewerId;
    @Column(name = "viewed_at", nullable = false) private LocalDateTime viewedAt = LocalDateTime.now();

    public StoryView() {}
    public StoryView(Long storyId, Long viewerId) { this.storyId = storyId; this.viewerId = viewerId; }
    public Long getViewerId() { return viewerId; }
    public LocalDateTime getViewedAt() { return viewedAt; }
}
