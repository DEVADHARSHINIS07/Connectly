package com.connectly.connectly.repository;

import com.connectly.connectly.entity.StoryView;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StoryViewRepository extends JpaRepository<StoryView, Long> {
    boolean existsByStoryIdAndViewerId(Long storyId, Long viewerId);
    List<StoryView> findByStoryIdOrderByViewedAtDesc(Long storyId);
    void deleteByStoryId(Long storyId);
}
