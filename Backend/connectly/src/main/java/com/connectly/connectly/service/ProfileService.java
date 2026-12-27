package com.connectly.connectly.service;

import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ProfileService {
    public record Profile(Long id, String name, String about, String connectId, boolean hasAvatar) {}

    private final UserRepository users;
    private final FileStorageService storage;
    private final PrivacyService privacy;

    public ProfileService(UserRepository users, FileStorageService storage, PrivacyService privacy) {
        this.users = users;
        this.storage = storage;
        this.privacy = privacy;
    }

    private User byEmail(String email) {
        return users.findByEmail(email).orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    /** Own profile, or another enabled user's profile when neither side has blocked. */
    @Transactional(readOnly = true)
    public User visible(String viewerEmail, Long userId) {
        User viewer = byEmail(viewerEmail);
        if (userId == null || viewer.getId().equals(userId)) return viewer;
        return users.findById(userId)
                .filter(u -> u.isEnabled() && !privacy.isBlocked(viewer.getId(), u.getId()))
                .orElseThrow(() -> new IllegalArgumentException("Profile not available"));
    }

    public Profile toProfile(User u) {
        return new Profile(u.getId(), u.getName(), u.getAbout(), u.getConnectId(), u.getAvatarKey() != null);
    }

    @Transactional
    public Profile update(String email, String name, String about) {
        User me = byEmail(email);
        if (name != null) {
            String n = name.trim();
            if (n.isEmpty() || n.length() > 100) throw new IllegalArgumentException("Name must be 1 to 100 characters");
            me.setName(n);
        }
        if (about != null) {
            if (about.length() > 140) throw new IllegalArgumentException("About is limited to 140 characters");
            me.setAbout(about.trim());
        }
        return toProfile(me);
    }

    @Transactional
    public Profile setAvatar(String email, MultipartFile file) {
        User me = byEmail(email);
        if (file != null && file.getSize() > 5 * 1024 * 1024) throw new IllegalArgumentException("Avatar limit is 5 MB");
        FileStorageService.StoredFile stored = storage.store(file);
        if (!stored.contentType().startsWith("image/")) {
            storage.delete(stored.key());
            throw new IllegalArgumentException("Avatar must be an image");
        }
        removeAvatar(me);
        me.setAvatarKey(stored.key());
        return toProfile(me);
    }

    public void removeAvatar(User user) {
        if (user.getAvatarKey() != null) storage.delete(user.getAvatarKey());
        user.setAvatarKey(null);
    }

    @Transactional
    public void deleteAvatar(String email) { removeAvatar(byEmail(email)); }
}
