package com.connectly.connectly.controller;

import com.connectly.connectly.service.FileStorageService;
import com.connectly.connectly.service.ProfileService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    public record UpdateProfileRequest(String name, String about) {}

    private final ProfileService profiles;
    private final FileStorageService storage;

    public ProfileController(ProfileService profiles, FileStorageService storage) {
        this.profiles = profiles;
        this.storage = storage;
    }

    @GetMapping("/me")
    public ProfileService.Profile me(Authentication a) {
        return profiles.toProfile(profiles.visible(a.getName(), null));
    }

    @PutMapping("/me")
    public ProfileService.Profile update(@RequestBody UpdateProfileRequest r, Authentication a) {
        return profiles.update(a.getName(), r.name(), r.about());
    }

    @PostMapping(value = "/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileService.Profile avatar(@RequestParam("file") MultipartFile file, Authentication a) {
        return profiles.setAvatar(a.getName(), file);
    }

    @DeleteMapping("/me/avatar")
    public void removeAvatar(Authentication a) { profiles.deleteAvatar(a.getName()); }

    @GetMapping("/users/{userId}")
    public ProfileService.Profile user(@PathVariable Long userId, Authentication a) {
        return profiles.toProfile(profiles.visible(a.getName(), userId));
    }

    @GetMapping("/users/{userId}/avatar")
    public ResponseEntity<Resource> userAvatar(@PathVariable Long userId, Authentication a) {
        String key = profiles.visible(a.getName(), userId).getAvatarKey();
        if (key == null) return ResponseEntity.notFound().build();
        Resource file = new FileSystemResource(storage.resolve(key));
        return ResponseEntity.ok()
                .contentType(MediaTypeFactory.getMediaType(file).orElse(MediaType.APPLICATION_OCTET_STREAM))
                .header("X-Content-Type-Options", "nosniff")
                .body(file);
    }
}
