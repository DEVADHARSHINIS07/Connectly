package com.connectly.connectly.controller;
import com.connectly.connectly.dto.*;
import com.connectly.connectly.service.ScheduledMessageService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/chat/scheduled-messages") public class ScheduledMessageController {
 private final ScheduledMessageService service; public ScheduledMessageController(ScheduledMessageService s){service=s;}
 @PostMapping public ResponseEntity<ScheduledMessageResponse> schedule(@RequestBody ScheduleMessageRequest r,Authentication a){return ResponseEntity.ok(service.schedule(a.getName(),r));}
 @GetMapping public List<ScheduledMessageResponse> list(Authentication a){return service.list(a.getName());}
 @DeleteMapping("/{id}") public ResponseEntity<Void> cancel(@PathVariable Long id,Authentication a){service.cancel(a.getName(),id);return ResponseEntity.noContent().build();}
}
