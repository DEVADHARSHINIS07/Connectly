package com.connectly.connectly.controller;

import com.connectly.connectly.dto.*;
import com.connectly.connectly.service.PrivacyService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class PrivacyController {
 private final PrivacyService privacy;
 public PrivacyController(PrivacyService privacy){this.privacy=privacy;}
 @GetMapping("/privacy/settings") public PrivacySettingsResponse getPrivacy(Authentication a){return privacy.getPrivacy(a.getName());}
 @PutMapping("/privacy/settings") public PrivacySettingsResponse updatePrivacy(@RequestBody PrivacySettingsRequest r,Authentication a){return privacy.updatePrivacy(a.getName(),r);}
 @GetMapping("/privacy/blocks") public List<BlockedUserResponse> getBlocks(Authentication a){return privacy.getBlocked(a.getName());}
 @PostMapping("/privacy/blocks/{userId}") public ResponseEntity<Void> block(@PathVariable Long userId,Authentication a){privacy.block(a.getName(),userId);return ResponseEntity.noContent().build();}
 @DeleteMapping("/privacy/blocks/{userId}") public ResponseEntity<Void> unblock(@PathVariable Long userId,Authentication a){privacy.unblock(a.getName(),userId);return ResponseEntity.noContent().build();}
 @GetMapping("/notifications/preferences") public NotificationPreferencesResponse getNotifications(Authentication a){return privacy.getNotifications(a.getName());}
 @PutMapping("/notifications/preferences") public NotificationPreferencesResponse updateNotifications(@RequestBody NotificationPreferencesRequest r,Authentication a){return privacy.updateNotifications(a.getName(),r);}
}
