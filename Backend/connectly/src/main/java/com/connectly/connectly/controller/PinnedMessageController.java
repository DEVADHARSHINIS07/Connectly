package com.connectly.connectly.controller;
import com.connectly.connectly.dto.PinnedMessageResponse;
import com.connectly.connectly.service.PinnedMessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/chat") public class PinnedMessageController {
 private final PinnedMessageService service; public PinnedMessageController(PinnedMessageService s){service=s;}
 @PostMapping("/messages/{messageId}/pin") public ResponseEntity<PinnedMessageResponse> pin(@PathVariable Long messageId,Authentication a){return ResponseEntity.ok(service.pin(a.getName(),messageId));}
 @DeleteMapping("/messages/{messageId}/pin") public ResponseEntity<Void> unpin(@PathVariable Long messageId,Authentication a){service.unpin(a.getName(),messageId);return ResponseEntity.noContent().build();}
 @GetMapping("/conversations/{conversationId}/pinned-messages") public List<PinnedMessageResponse> list(@PathVariable Long conversationId,Authentication a){return service.list(a.getName(),conversationId);}
}
