package com.connectly.connectly.controller;

import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.service.ChatService;
import com.connectly.connectly.service.FileStorageService;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@RequestMapping("/api/chat")
public class AttachmentController {
    private final ChatService chatService;
    private final FileStorageService storageService;
    private final SimpMessagingTemplate messagingTemplate;

    public AttachmentController(ChatService chatService, FileStorageService storageService,
                                SimpMessagingTemplate messagingTemplate) {
        this.chatService = chatService;
        this.storageService = storageService;
        this.messagingTemplate = messagingTemplate;
    }

    @PostMapping(value = "/conversations/{conversationId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MessageResponse> upload(
            @PathVariable Long conversationId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(defaultValue = "DOCUMENT") String type,
            @RequestParam(required = false) String caption,
            @RequestParam(defaultValue = "false") boolean encrypted,
            Authentication authentication) {
        MessageResponse message = chatService.uploadAttachment(
                authentication.getName(), conversationId, file, type, caption, encrypted);
        messagingTemplate.convertAndSend("/topic/conversations/" + conversationId, message);
        return ResponseEntity.ok(message);
    }

    @GetMapping("/attachments/{attachmentId}")
    public ResponseEntity<Resource> download(
            @PathVariable Long attachmentId, Authentication authentication) throws Exception {
        var attachment = chatService.getAttachmentForUser(authentication.getName(), attachmentId);
        Path path = storageService.resolve(attachment.storageKey());
        if (!Files.exists(path) || !Files.isRegularFile(path)) return ResponseEntity.notFound().build();
        Resource resource = new UrlResource(path.toUri());
        MediaType mediaType;
        try { mediaType = MediaType.parseMediaType(attachment.contentType()); }
        catch (Exception ex) { mediaType = MediaType.APPLICATION_OCTET_STREAM; }
        boolean inline = mediaType.getType().equals("image") || mediaType.getType().equals("video") || mediaType.getType().equals("audio") || mediaType.equals(MediaType.APPLICATION_PDF);
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(attachment.originalName(), java.nio.charset.StandardCharsets.UTF_8).build();
        return ResponseEntity.ok().contentType(mediaType).contentLength(attachment.fileSize())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(resource);
    }
}
