package com.connectly.connectly.controller;

import com.connectly.connectly.entity.Story;
import com.connectly.connectly.service.FileStorageService;
import com.connectly.connectly.service.StoryService;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.List;

@RestController
@RequestMapping("/api/stories")
public class StoryController {
    private final StoryService stories;
    private final FileStorageService storage;

    public StoryController(StoryService stories, FileStorageService storage) {
        this.stories = stories;
        this.storage = storage;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public StoryService.StoryInfo create(@RequestParam(required = false) String text,
                                         @RequestParam(required = false) MultipartFile file, Authentication a) {
        return stories.create(a.getName(), text, file);
    }

    @GetMapping("/feed")
    public List<StoryService.StoryInfo> feed(Authentication a) { return stories.feed(a.getName()); }

    @GetMapping("/me")
    public List<StoryService.StoryInfo> mine(Authentication a) { return stories.mine(a.getName()); }

    @GetMapping("/{id}/media")
    public ResponseEntity<Resource> media(@PathVariable Long id, Authentication a) {
        Story story = stories.accessible(a.getName(), id);
        if (story.getStorageKey() == null) return ResponseEntity.notFound().build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(story.getContentType()))
                .header("X-Content-Type-Options", "nosniff")
                .body(new FileSystemResource(storage.resolve(story.getStorageKey())));
    }

    @PostMapping("/{id}/view")
    public void view(@PathVariable Long id, Authentication a) { stories.markViewed(a.getName(), id); }

    @GetMapping("/{id}/viewers")
    public List<StoryService.Viewer> viewers(@PathVariable Long id, Authentication a) {
        return stories.viewers(a.getName(), id);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable Long id, Authentication a) { stories.delete(a.getName(), id); }
}
