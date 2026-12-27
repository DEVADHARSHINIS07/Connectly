package com.connectly.connectly.service;

import com.connectly.connectly.entity.Story;
import com.connectly.connectly.entity.StoryView;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.StoryRepository;
import com.connectly.connectly.repository.StoryViewRepository;
import com.connectly.connectly.repository.UserRepository;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Stories are visible to contacts for 24 hours. They are NOT end-to-end encrypted. */
@Service
public class StoryService {
    public record StoryInfo(Long id, Long ownerId, String ownerName, String text, String contentType,
                            boolean hasMedia, LocalDateTime createdAt, LocalDateTime expiresAt, boolean viewed) {}
    public record Viewer(Long userId, String name, LocalDateTime viewedAt) {}

    private final StoryRepository stories;
    private final StoryViewRepository views;
    private final UserRepository users;
    private final ContactService contacts;
    private final FileStorageService storage;

    public StoryService(StoryRepository stories, StoryViewRepository views, UserRepository users,
                        ContactService contacts, FileStorageService storage) {
        this.stories = stories;
        this.views = views;
        this.users = users;
        this.contacts = contacts;
        this.storage = storage;
    }

    @Transactional
    public StoryInfo create(String email, String text, MultipartFile file) {
        User me = contacts.me(email);
        String clean = text == null || text.isBlank() ? null : text.trim();
        boolean hasFile = file != null && !file.isEmpty();
        if (clean == null && !hasFile) throw new IllegalArgumentException("A story needs text or media");
        if (clean != null && clean.length() > 700) throw new IllegalArgumentException("Story text is limited to 700 characters");
        Story story = new Story();
        story.setOwnerId(me.getId());
        story.setText(clean);
        if (hasFile) {
            if (file.getSize() > 30L * 1024 * 1024) throw new IllegalArgumentException("Story media limit is 30 MB");
            FileStorageService.StoredFile stored = storage.store(file);
            if (!stored.contentType().startsWith("image/") && !stored.contentType().startsWith("video/")) {
                storage.delete(stored.key());
                throw new IllegalArgumentException("Story media must be an image or video");
            }
            story.setStorageKey(stored.key());
            story.setContentType(stored.contentType());
        }
        return info(stories.save(story), me, me.getId());
    }

    @Transactional(readOnly = true)
    public List<StoryInfo> feed(String email) {
        User me = contacts.me(email);
        List<Long> ids = contacts.contacts(me.getId()).stream().map(User::getId).toList();
        if (ids.isEmpty()) return List.of();
        return stories.findByOwnerIdInAndExpiresAtAfterOrderByCreatedAtDesc(ids, LocalDateTime.now()).stream()
                .map(s -> info(s, users.findById(s.getOwnerId()).orElseThrow(), me.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StoryInfo> mine(String email) {
        User me = contacts.me(email);
        return stories.findByOwnerIdInAndExpiresAtAfterOrderByCreatedAtDesc(List.of(me.getId()), LocalDateTime.now())
                .stream().map(s -> info(s, me, me.getId())).toList();
    }

    /** Returns the story only if it is unexpired and the viewer is the owner or a contact. */
    @Transactional(readOnly = true)
    public Story accessible(String email, Long storyId) {
        User me = contacts.me(email);
        return stories.findById(storyId)
                .filter(s -> s.getExpiresAt().isAfter(LocalDateTime.now()))
                .filter(s -> s.getOwnerId().equals(me.getId()) || contacts.isContact(me.getId(), s.getOwnerId()))
                .orElseThrow(() -> new IllegalArgumentException("Story not available"));
    }

    @Transactional
    public void markViewed(String email, Long storyId) {
        Story story = accessible(email, storyId);
        Long me = contacts.me(email).getId();
        if (!story.getOwnerId().equals(me) && !views.existsByStoryIdAndViewerId(storyId, me)) {
            views.save(new StoryView(storyId, me));
        }
    }

    @Transactional(readOnly = true)
    public List<Viewer> viewers(String email, Long storyId) {
        requireOwn(email, storyId);
        List<Viewer> result = new ArrayList<>();
        for (StoryView v : views.findByStoryIdOrderByViewedAtDesc(storyId)) {
            users.findById(v.getViewerId()).ifPresent(u -> result.add(new Viewer(u.getId(), u.getName(), v.getViewedAt())));
        }
        return result;
    }

    @Transactional
    public void delete(String email, Long storyId) { remove(requireOwn(email, storyId)); }

    @Transactional
    public void deleteAllOf(Long ownerId) { stories.findByOwnerId(ownerId).forEach(this::remove); }

    @Scheduled(fixedDelay = 60000)
    @Transactional
    public void removeExpired() { stories.findByExpiresAtLessThanEqual(LocalDateTime.now()).forEach(this::remove); }

    private Story requireOwn(String email, Long storyId) {
        Long me = contacts.me(email).getId();
        return stories.findById(storyId).filter(s -> s.getOwnerId().equals(me))
                .orElseThrow(() -> new IllegalArgumentException("Story not found"));
    }

    private void remove(Story story) {
        views.deleteByStoryId(story.getId());
        if (story.getStorageKey() != null) {
            try { storage.delete(story.getStorageKey()); } catch (RuntimeException ignored) { }
        }
        stories.delete(story);
    }

    private StoryInfo info(Story s, User owner, Long viewerId) {
        return new StoryInfo(s.getId(), s.getOwnerId(), owner.getName(), s.getText(), s.getContentType(),
                s.getStorageKey() != null, s.getCreatedAt(), s.getExpiresAt(),
                views.existsByStoryIdAndViewerId(s.getId(), viewerId));
    }
}
