
package com.connectly.connectly.service;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.dto.MessageReactionSummary;
import com.connectly.connectly.dto.PagedMessagesResponse;
import com.connectly.connectly.dto.AttachmentResponse;
import com.connectly.connectly.dto.ConversationSettingsRequest;
import com.connectly.connectly.dto.ConversationSettingsResponse;

import com.connectly.connectly.entity.Conversation;
import com.connectly.connectly.entity.ConversationMember;
import com.connectly.connectly.entity.Message;
import com.connectly.connectly.entity.MessageHiddenForUser;
import com.connectly.connectly.entity.MessageStatus;
import com.connectly.connectly.entity.MessageReaction;
import com.connectly.connectly.entity.MessageAttachment;
import com.connectly.connectly.entity.ConversationUserSetting;
import com.connectly.connectly.entity.User;

import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.ConversationRepository;
import com.connectly.connectly.repository.MessageRepository;
import com.connectly.connectly.repository.MessageHiddenForUserRepository;
import com.connectly.connectly.repository.UserRepository;
import com.connectly.connectly.repository.MessageReactionRepository;
import com.connectly.connectly.repository.MessageAttachmentRepository;
import com.connectly.connectly.repository.ConversationUserSettingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.multipart.MultipartFile;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.LocalDateTime;

@Service
public class ChatService {

    private final UserRepository userRepository;
    private final ConversationRepository conversationRepository;
    private final ConversationMemberRepository memberRepository;
    private final MessageRepository messageRepository;
    private final MessageHiddenForUserRepository hiddenMessageRepository;
    private final MessageReactionRepository reactionRepository;
    private final MessageAttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final ConversationUserSettingRepository settingsRepository;
    private final PrivacyService privacyService;
    private final CryptoPolicyService cryptoPolicy;

    public ChatService(
            UserRepository userRepository,
            ConversationRepository conversationRepository,
            ConversationMemberRepository memberRepository,
            MessageRepository messageRepository,
            MessageHiddenForUserRepository hiddenMessageRepository,
            MessageReactionRepository reactionRepository,
            MessageAttachmentRepository attachmentRepository,
            FileStorageService fileStorageService,
            ConversationUserSettingRepository settingsRepository,
            PrivacyService privacyService,
            CryptoPolicyService cryptoPolicy) {

        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.messageRepository = messageRepository;
        this.hiddenMessageRepository = hiddenMessageRepository;
        this.reactionRepository = reactionRepository;
        this.attachmentRepository = attachmentRepository;
        this.fileStorageService = fileStorageService;
        this.settingsRepository = settingsRepository;
        this.privacyService = privacyService;
        this.cryptoPolicy = cryptoPolicy;
    }

    private ConversationUserSetting getOrCreateSettings(User user, Conversation conversation) {
        return settingsRepository.findByConversation_IdAndUser_Id(conversation.getId(), user.getId())
                .orElseGet(() -> {
                    ConversationUserSetting setting = new ConversationUserSetting();
                    setting.setConversation(conversation);
                    setting.setUser(user);
                    return settingsRepository.save(setting);
                });
    }

    private ConversationUserSetting findSettingsOrDefault(User user, Conversation conversation) {
        return settingsRepository.findByConversation_IdAndUser_Id(conversation.getId(), user.getId())
                .orElseGet(() -> {
                    ConversationUserSetting setting = new ConversationUserSetting();
                    setting.setConversation(conversation);
                    setting.setUser(user);
                    return setting;
                });
    }

    @Transactional
    public ConversationSettingsResponse updateConversationSettings(String email, Long conversationId,
                                                                   ConversationSettingsRequest request) {
        if (request == null) throw new IllegalArgumentException("Settings are required");
        User user = requireConversationMember(email, conversationId);
        Conversation conversation = conversationRepository.findById(conversationId).orElseThrow();
        ConversationUserSetting setting = getOrCreateSettings(user, conversation);
        if (request.archived() != null) setting.setArchived(request.archived());
        if (request.pinned() != null) setting.setPinned(request.pinned());
        if (request.muted() != null) setting.setMuted(request.muted());
        return toSettingsResponse(settingsRepository.save(setting));
    }

    @Transactional
    public ConversationSettingsResponse clearConversation(String email, Long conversationId) {
        User user = requireConversationMember(email, conversationId);
        Conversation conversation = conversationRepository.findById(conversationId).orElseThrow();
        ConversationUserSetting setting = getOrCreateSettings(user, conversation);
        setting.setClearedAt(LocalDateTime.now());
        return toSettingsResponse(settingsRepository.save(setting));
    }

    @Transactional
    public ConversationSettingsResponse deleteConversationForUser(String email, Long conversationId) {
        User user = requireConversationMember(email, conversationId);
        Conversation conversation = conversationRepository.findById(conversationId).orElseThrow();
        ConversationUserSetting setting = getOrCreateSettings(user, conversation);
        setting.setDeletedAt(LocalDateTime.now());
        return toSettingsResponse(settingsRepository.save(setting));
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> getArchivedConversations(String email) {
        User user = getUser(email);
        return settingsRepository.findByUser_Id(user.getId()).stream()
                .filter(s -> s.isArchived() && s.getDeletedAt() == null && "DIRECT".equals(s.getConversation().getType()))
                .map(s -> {
                    Conversation c = s.getConversation();
                    List<ConversationMember> members = memberRepository.findByConversation_Id(c.getId());
                    User other = members.stream().map(ConversationMember::getUser)
                            .filter(u -> !u.getId().equals(user.getId())).findFirst().orElse(null);
                    Message last = messageRepository.findTopByConversation_IdOrderBySentAtDesc(c.getId()).orElse(null);
                    boolean clearedPreview = last != null && s.getClearedAt() != null && !last.getSentAt().isAfter(s.getClearedAt());
                    String lastContent = last == null || clearedPreview ? null : (last.isExpired() ? "This message has expired"
                            : (last.isDeletedForEveryone() ? "This message was deleted" : last.getContent()));
                    return new ConversationResponse(c.getId(), other == null ? null : other.getId(),
                            other == null ? null : other.getName(), other == null ? null : other.getConnectId(),
                            lastContent, last == null || clearedPreview ? null : last.getSentAt(), c.getCreatedAt(),
                            c.getType(), c.getName(), members.size(), members.stream()
                                    .filter(m -> m.getUser().getId().equals(user.getId()))
                                    .map(ConversationMember::getRole).findFirst().orElse("MEMBER"),
                            true, s.isPinned(), s.isMuted());
                }).toList();
    }

    private ConversationSettingsResponse toSettingsResponse(ConversationUserSetting setting) {
        return new ConversationSettingsResponse(setting.getConversation().getId(), setting.isArchived(),
                setting.isPinned(), setting.isMuted(), setting.getClearedAt(), setting.getDeletedAt());
    }

    // =====================================
    // GET ALL CONVERSATIONS
    // =====================================

    @Transactional(readOnly = true)
    public List<ConversationResponse> getConversations(String email) {
        User currentUser = getUser(email);
        List<ConversationMember> memberships = memberRepository.findByUser_Id(currentUser.getId());
        return memberships.stream()
                .filter(m -> "DIRECT".equals(m.getConversation().getType()))
                .map(membership -> {
            Conversation conversation = membership.getConversation();
            List<ConversationMember> members = memberRepository.findByConversation_Id(conversation.getId());
            ConversationUserSetting setting = findSettingsOrDefault(currentUser, conversation);
            if (setting.getDeletedAt() != null || setting.isArchived()) return null;
            User otherUser = members.stream().map(ConversationMember::getUser)
                    .filter(user -> !user.getId().equals(currentUser.getId())).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Conversation member not found"));
            Message lastMessage = messageRepository.findTopByConversation_IdOrderBySentAtDesc(conversation.getId()).orElse(null);
            boolean clearedPreview = lastMessage != null && setting.getClearedAt() != null
                    && !lastMessage.getSentAt().isAfter(setting.getClearedAt());
            String lastContent = lastMessage == null || clearedPreview ? null : (lastMessage.isExpired()
                    ? "This message has expired" : (lastMessage.isDeletedForEveryone()
                    ? "This message was deleted" : lastMessage.getContent()));
            return new ConversationResponse(conversation.getId(), otherUser == null ? null : otherUser.getId(),
                    otherUser.getName(),
                    otherUser == null ? null : otherUser.getConnectId(), lastContent,
                    lastMessage == null || clearedPreview ? null : lastMessage.getSentAt(), conversation.getCreatedAt(),
                    conversation.getType(), conversation.getName(), members.size(), membership.getRole(),
                    setting.isArchived(), setting.isPinned(), setting.isMuted());
        }).filter(java.util.Objects::nonNull)
          .sorted(java.util.Comparator.comparing(ConversationResponse::pinned).reversed()
                  .thenComparing(ConversationResponse::lastMessageAt,
                          java.util.Comparator.nullsLast(java.util.Comparator.reverseOrder())))
          .toList();
    }

    // =====================================
    // CREATE OR GET ONE-TO-ONE CONVERSATION
    // =====================================

    @Transactional
    public ConversationResponse createConversation(
            String email,
            Long receiverId) {

        User currentUser = getUser(email);

        User receiver = userRepository.findById(receiverId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Receiver user not found"
                        )
                );

        if (currentUser.getId().equals(receiver.getId())) {
            throw new IllegalArgumentException(
                    "You cannot create a conversation with yourself"
            );
        }
        if (privacyService.isBlocked(currentUser.getId(), receiver.getId())) {
            throw new IllegalArgumentException("This user is blocked; direct messaging is unavailable");
        }

        List<Conversation> existingConversations =
                memberRepository.findSharedConversations(
                        currentUser.getId(),
                        receiver.getId()
                );

        if (!existingConversations.isEmpty()) {
            Conversation existing = existingConversations.get(0);
            ConversationUserSetting setting = getOrCreateSettings(currentUser, existing);
            setting.setDeletedAt(null);
            setting.setArchived(false);
            settingsRepository.save(setting);
            return buildConversationResponse(existing, receiver, currentUser);
        }

        Conversation conversation = new Conversation();
        // Unique key: at most one conversation per pair, even under concurrent requests.
        conversation.setDirectKey(Math.min(currentUser.getId(), receiver.getId()) + ":"
                + Math.max(currentUser.getId(), receiver.getId()));
        Conversation savedConversation =
                conversationRepository.save(conversation);

        ConversationMember firstMember = new ConversationMember();
        firstMember.setConversation(savedConversation);
        firstMember.setUser(currentUser);

        ConversationMember secondMember = new ConversationMember();
        secondMember.setConversation(savedConversation);
        secondMember.setUser(receiver);

        memberRepository.save(firstMember);
        memberRepository.save(secondMember);

        return buildConversationResponse(savedConversation, receiver, currentUser);
    }

    @Transactional
    public Integer updateDisappearingSeconds(String email, Long conversationId, Integer seconds) {
        requireConversationMember(email, conversationId);
        if (seconds == null || seconds < 0 || seconds > 2592000) {
            throw new IllegalArgumentException("Disappearing duration must be 0 to 2592000 seconds");
        }
        Conversation conversation = conversationRepository.findById(conversationId).orElseThrow();
        conversation.setDisappearingSeconds(seconds == 0 ? null : seconds);
        conversationRepository.save(conversation);
        return conversation.getDisappearingSeconds() == null ? 0 : conversation.getDisappearingSeconds();
    }

    @Transactional(readOnly = true)
    public Integer getDisappearingSeconds(String email, Long conversationId) {
        requireConversationMember(email, conversationId);
        return conversationRepository.findById(conversationId).orElseThrow().getDisappearingSeconds() == null
                ? 0 : conversationRepository.findById(conversationId).orElseThrow().getDisappearingSeconds();
    }

    // =====================================
    // GET MESSAGE HISTORY
    // =====================================

    @Transactional(readOnly = true)
    public List<MessageResponse> getMessages(
            String email,
            Long conversationId) {

        User currentUser = getUser(email);

        boolean isMember =
                memberRepository.existsByConversation_IdAndUser_Id(
                        conversationId,
                        currentUser.getId()
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "You are not a member of this conversation"
            );
        }

        ConversationUserSetting setting = findSettingsOrDefault(currentUser,
                conversationRepository.findById(conversationId).orElseThrow());
        if (setting.getDeletedAt() != null) throw new IllegalArgumentException("Conversation has been deleted for you");
        return messageRepository.findVisibleMessagesUnpaged(
                        conversationId, currentUser.getId(), setting.getClearedAt())
                .stream()
                .map(message -> toMessageResponse(message))
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedMessagesResponse getMessagesPage(
            String email, Long conversationId, int page, int size) {
        User currentUser = requireConversationMember(email, conversationId);
        validatePage(page, size);
        ConversationUserSetting setting = findSettingsOrDefault(currentUser,
                conversationRepository.findById(conversationId).orElseThrow());
        if (setting.getDeletedAt() != null) throw new IllegalArgumentException("Conversation has been deleted for you");
        Page<Message> result = messageRepository.findVisibleMessages(
                conversationId, currentUser.getId(), setting.getClearedAt(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "sentAt")));
        List<MessageResponse> content = result.getContent().stream()
                .map(message -> toMessageResponse(message)).toList();
        return new PagedMessagesResponse(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(),
                result.hasNext(), result.hasPrevious());
    }

    @Transactional(readOnly = true)
    public PagedMessagesResponse searchMessages(
            String email, Long conversationId, String keyword,
            LocalDateTime fromDate, LocalDateTime toDate, int page, int size) {
        if (cryptoPolicy.isRequired()) {
            throw new IllegalArgumentException("Messages are end-to-end encrypted; search on the client after decrypting");
        }
        User currentUser = requireConversationMember(email, conversationId);
        validatePage(page, size);
        if (keyword == null || keyword.isBlank()) {
            throw new IllegalArgumentException("Search keyword is required");
        }
        if (keyword.length() > 200) {
            throw new IllegalArgumentException("Search keyword is too long");
        }
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new IllegalArgumentException("fromDate must be before toDate");
        }
        ConversationUserSetting setting = findSettingsOrDefault(currentUser,
                conversationRepository.findById(conversationId).orElseThrow());
        if (setting.getDeletedAt() != null) throw new IllegalArgumentException("Conversation has been deleted for you");
        Page<Message> result = messageRepository.searchVisibleMessages(
                conversationId, currentUser.getId(), keyword.trim(), fromDate, toDate, setting.getClearedAt(),
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "sentAt")));
        List<MessageResponse> content = result.getContent().stream()
                .map(message -> toMessageResponse(message)).toList();
        return new PagedMessagesResponse(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages(),
                result.hasNext(), result.hasPrevious());
    }

    private void validatePage(int page, int size) {
        if (page < 0) throw new IllegalArgumentException("page cannot be negative");
        if (size < 1 || size > 100) throw new IllegalArgumentException("size must be between 1 and 100");
    }

    @Transactional(readOnly = true)
    public void validateCanSend(String email, Long conversationId) {
        User user = requireConversationMember(email, conversationId);
        ensureConversationNotDeleted(user, conversationId);
        ensureDirectMessagingAllowed(user, conversationId);
    }

    private void ensureConversationNotDeleted(User user, Long conversationId) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        ConversationUserSetting setting = findSettingsOrDefault(user, conversation);
        if (setting.getDeletedAt() != null) throw new IllegalArgumentException("Conversation has been deleted for you; restore it before sending");
    }

    @Transactional
    public ConversationSettingsResponse restoreConversationForUser(String email, Long conversationId) {
        User user = requireConversationMember(email, conversationId);
        Conversation conversation = conversationRepository.findById(conversationId).orElseThrow();
        ConversationUserSetting setting = getOrCreateSettings(user, conversation);
        setting.setDeletedAt(null);
        return toSettingsResponse(settingsRepository.save(setting));
    }

    private User requireConversationMember(String email, Long conversationId) {
        if (conversationId == null) throw new IllegalArgumentException("Conversation id is required");
        User user = getUser(email);
        if (!memberRepository.existsByConversation_IdAndUser_Id(conversationId, user.getId())) {
            throw new IllegalArgumentException("You are not a member of this conversation");
        }
        return user;
    }

    // =====================================
    // CHECK CONVERSATION MEMBERSHIP
    // =====================================

    @Transactional(readOnly = true)
    public boolean isMember(String email, Long conversationId) {

        if (email == null || conversationId == null) {
            return false;
        }

        User user = getUser(email);

        return memberRepository.existsByConversation_IdAndUser_Id(
                conversationId,
                user.getId()
        );
    }

    // =====================================
    // SAVE MESSAGE (REAL-TIME)
    // =====================================

    private void ensureDirectMessagingAllowed(User sender, Long conversationId) {
        List<ConversationMember> participants = memberRepository.findByConversation_Id(conversationId);
        participants.stream().map(ConversationMember::getUser)
                .filter(user -> !user.getId().equals(sender.getId()))
                .findFirst().ifPresent(other -> {
                    if (privacyService.isBlocked(sender.getId(), other.getId())) {
                        throw new IllegalArgumentException("Messaging is unavailable because one user has blocked the other");
                    }
                });
    }

    @Transactional
    public MessageResponse saveMessage(String email, Long conversationId, String content) {
        return saveMessage(email, conversationId, content, null);
    }

    @Transactional
    public MessageResponse saveMessage(
            String email,
            Long conversationId,
            String content,
            Long replyToMessageId) {

        if (conversationId == null) {
            throw new IllegalArgumentException(
                    "Conversation id is required"
            );
        }

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "Message cannot be empty"
            );
        }

        User sender = getUser(email);

        boolean isMember =
                memberRepository.existsByConversation_IdAndUser_Id(
                        conversationId,
                        sender.getId()
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "You are not a member of this conversation"
            );
        }
        ensureConversationNotDeleted(sender, conversationId);
        ensureDirectMessagingAllowed(sender, conversationId);

        Conversation conversation =
                conversationRepository.findById(conversationId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Conversation not found"
                                )
                        );

        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        cryptoPolicy.checkText(content.trim(), sender.getId(), conversationId);
        message.setContent(content.trim());

        if (replyToMessageId != null) {
            Message repliedMessage = messageRepository.findById(replyToMessageId)
                    .orElseThrow(() -> new IllegalArgumentException("Replied message not found"));
            if (!repliedMessage.getConversation().getId().equals(conversationId)) {
                throw new IllegalArgumentException("Reply target must belong to the same conversation");
            }
            if (repliedMessage.isDeletedForEveryone() || repliedMessage.isExpired()) {
                throw new IllegalArgumentException("Cannot reply to a deleted message");
            }
            message.setReplyToMessage(repliedMessage);
        }

        if (conversation.getDisappearingSeconds() != null && conversation.getDisappearingSeconds() > 0) {
            message.setExpiresAt(LocalDateTime.now().plusSeconds(conversation.getDisappearingSeconds()));
        }
        Message saved = messageRepository.save(message);

        conversation.setLastMessageAt(saved.getSentAt());
        conversationRepository.save(conversation);

        return toMessageResponse(saved);
    }

    @Transactional
    public MessageResponse forwardMessage(String email, Long messageId, Long targetConversationId, String encryptedContent) {
        User currentUser = requireConversationMember(email, targetConversationId);
        ensureConversationNotDeleted(currentUser, targetConversationId);
        ensureDirectMessagingAllowed(currentUser, targetConversationId);
        Message original = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        User sourceMember = requireConversationMember(email, original.getConversation().getId());
        ensureConversationNotDeleted(sourceMember, original.getConversation().getId());
        if (original.isDeletedForEveryone() || original.isExpired()) throw new IllegalArgumentException("Deleted or expired messages cannot be forwarded");
        Message forwarded = new Message();
        Conversation targetConversation = conversationRepository.findById(targetConversationId)
                .orElseThrow(() -> new IllegalArgumentException("Target conversation not found"));
        forwarded.setConversation(targetConversation);
        if (targetConversation.getDisappearingSeconds() != null && targetConversation.getDisappearingSeconds() > 0) {
            forwarded.setExpiresAt(LocalDateTime.now().plusSeconds(targetConversation.getDisappearingSeconds()));
        }
        forwarded.setSender(currentUser);
        // The server cannot re-encrypt: the client must supply ciphertext for the target pair.
        String forwardedContent = encryptedContent != null ? encryptedContent : original.getContent();
        cryptoPolicy.checkText(forwardedContent, currentUser.getId(), targetConversationId);
        forwarded.setContent(forwardedContent);
        forwarded.setForwarded(true);
        forwarded.setForwardedFromMessageId(original.getId());
        Message saved = messageRepository.save(forwarded);
        List<String> copiedKeys = new java.util.ArrayList<>();
        try {
            for (MessageAttachment originalAttachment : attachmentRepository.findByMessage_Id(original.getId())) {
                FileStorageService.StoredFile copy = fileStorageService.duplicate(
                        originalAttachment.getStorageKey(), originalAttachment.getOriginalName(),
                        originalAttachment.getContentType(), originalAttachment.getFileSize());
                copiedKeys.add(copy.key());
                MessageAttachment copiedAttachment = new MessageAttachment();
                copiedAttachment.setMessage(saved);
                copiedAttachment.setOriginalName(copy.originalName());
                copiedAttachment.setStorageKey(copy.key());
                copiedAttachment.setContentType(copy.contentType());
                copiedAttachment.setAttachmentType(originalAttachment.getAttachmentType());
                copiedAttachment.setFileSize(copy.size());
                attachmentRepository.save(copiedAttachment);
            }
            targetConversation.setLastMessageAt(saved.getSentAt());
            return toMessageResponse(saved);
        } catch (RuntimeException ex) {
            copiedKeys.forEach(key -> { try { fileStorageService.delete(key); } catch (RuntimeException ignored) { } });
            throw ex;
        }
    }

    @Transactional
    public MessageResponse addReaction(String email, Long messageId, String emoji) {
        User currentUser = getUser(email);
        if (emoji == null || emoji.isBlank() || emoji.length() > 16) {
            throw new IllegalArgumentException("A valid emoji is required (maximum 16 characters)");
        }
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        requireConversationMember(email, message.getConversation().getId());
        if (message.isDeletedForEveryone() || message.isExpired()) throw new IllegalArgumentException("Cannot react to a deleted or expired message");
        if (reactionRepository.findByMessage_IdAndUser_IdAndEmoji(messageId, currentUser.getId(), emoji).isEmpty()) {
            MessageReaction reaction = new MessageReaction();
            reaction.setMessage(message);
            reaction.setUser(currentUser);
            reaction.setEmoji(emoji);
            reactionRepository.save(reaction);
        }
        return toMessageResponse(message);
    }

    @Transactional
    public MessageResponse removeReaction(String email, Long messageId, String emoji) {
        User currentUser = getUser(email);
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        requireConversationMember(email, message.getConversation().getId());
        if (emoji == null || emoji.isBlank()) throw new IllegalArgumentException("Emoji is required");
        reactionRepository.deleteByMessage_IdAndUser_IdAndEmoji(messageId, currentUser.getId(), emoji);
        return toMessageResponse(message);
    }

    @Transactional
    public MessageResponse uploadAttachment(
            String email, Long conversationId, MultipartFile file,
            String requestedType, String caption, boolean encrypted) {
        User sender = requireConversationMember(email, conversationId);
        ensureConversationNotDeleted(sender, conversationId);
        ensureDirectMessagingAllowed(sender, conversationId);
        String type = requestedType == null ? "DOCUMENT" : requestedType.trim().toUpperCase();
        if (!List.of("IMAGE", "VIDEO", "DOCUMENT", "AUDIO", "VOICE").contains(type)) {
            throw new IllegalArgumentException("Unsupported attachment type");
        }
        if (cryptoPolicy.isRequired() && !encrypted) {
            throw new IllegalArgumentException("Attachments must be encrypted on the client (encrypted=true)");
        }
        if (encrypted || (caption != null && !caption.isBlank())) {
            // For encrypted files the envelope carries the file name, MIME type and file key.
            cryptoPolicy.checkText(caption == null ? "" : caption.trim(), sender.getId(), conversationId, encrypted);
        }
        FileStorageService.StoredFile stored = encrypted
                ? fileStorageService.storeEncrypted(file)
                : fileStorageService.store(file);
        boolean categoryMatches = encrypted || switch (type) {
            case "IMAGE" -> stored.contentType().startsWith("image/");
            case "VIDEO" -> stored.contentType().startsWith("video/");
            case "AUDIO", "VOICE" -> stored.contentType().startsWith("audio/");
            case "DOCUMENT" -> !stored.contentType().startsWith("image/")
                    && !stored.contentType().startsWith("video/")
                    && !stored.contentType().startsWith("audio/");
            default -> false;
        };

        if (!categoryMatches) {
            fileStorageService.delete(stored.key());
            throw new IllegalArgumentException("Selected attachment category does not match the file type");
        }
        String content = caption == null || caption.isBlank()
                ? "Shared a " + type.toLowerCase() + ": " + stored.originalName()
                : caption.trim();
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        Message message = new Message();
        message.setConversation(conversation);
        message.setSender(sender);
        message.setContent(content);
        if (conversation.getDisappearingSeconds() != null && conversation.getDisappearingSeconds() > 0) {
            message.setExpiresAt(LocalDateTime.now().plusSeconds(conversation.getDisappearingSeconds()));
        }
        try {
            Message savedMessage = messageRepository.save(message);
            MessageAttachment attachment = new MessageAttachment();
            attachment.setMessage(savedMessage);
            attachment.setOriginalName(stored.originalName());
            attachment.setStorageKey(stored.key());
            attachment.setContentType(stored.contentType());
            attachment.setAttachmentType(type);
            attachment.setFileSize(stored.size());
            attachmentRepository.save(attachment);
            conversation.setLastMessageAt(savedMessage.getSentAt());
            return toMessageResponse(savedMessage);
        } catch (RuntimeException ex) {
            fileStorageService.delete(stored.key());
            throw ex;
        }
    }

    @Transactional(readOnly = true)
    public AttachmentAccess getAttachmentForUser(String email, Long attachmentId) {
        MessageAttachment attachment = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new IllegalArgumentException("Attachment not found"));
        requireConversationMember(email, attachment.getMessage().getConversation().getId());
        if (attachment.getMessage().isDeletedForEveryone() || attachment.getMessage().isExpired()) {
            throw new IllegalArgumentException("Attachment is no longer available");
        }
        return new AttachmentAccess(attachment.getStorageKey(), attachment.getOriginalName(),
                attachment.getContentType(), attachment.getFileSize());
    }

    private AttachmentResponse toAttachmentResponse(MessageAttachment attachment) {
        return new AttachmentResponse(attachment.getId(), attachment.getOriginalName(),
                attachment.getContentType(), attachment.getAttachmentType(),
                attachment.getFileSize(), "/api/chat/attachments/" + attachment.getId(),
                attachment.getUploadedAt());
    }

    public record AttachmentAccess(String storageKey, String originalName,
                                   String contentType, long fileSize) {}

    // =====================================
    // EDIT OWN MESSAGE
    // =====================================

    @Transactional
    public MessageResponse editMessage(
            String email,
            Long messageId,
            String newContent) {

        if (messageId == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        if (newContent == null || newContent.isBlank()) {
            throw new IllegalArgumentException(
                    "Message cannot be empty"
            );
        }

        User currentUser = getUser(email);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found"
                        )
                );

        if (!memberRepository.existsByConversation_IdAndUser_Id(message.getConversation().getId(), currentUser.getId())) {
            throw new IllegalArgumentException("You are not a member of this conversation");
        }
        if (!message.getSender().getId().equals(currentUser.getId())) {
            throw new IllegalArgumentException("You can edit only your own messages");
        }

        if (message.isDeletedForEveryone() || message.isExpired()) {
            throw new IllegalArgumentException("Deleted or expired message cannot be edited");
        }

        cryptoPolicy.checkText(newContent.trim(), currentUser.getId(), message.getConversation().getId());
        message.setContent(newContent.trim());
        message.setEditedAt(LocalDateTime.now());

        Message updated = messageRepository.save(message);

        return toMessageResponse(updated);
    }

    // =====================================
    // DELETE MESSAGE FOR ME
    // =====================================

    @Transactional
    public void deleteMessageForMe(
            String email,
            Long messageId) {

        if (messageId == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        User currentUser = getUser(email);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found"
                        )
                );

        Long conversationId = message.getConversation().getId();

        boolean isMember =
                memberRepository.existsByConversation_IdAndUser_Id(
                        conversationId,
                        currentUser.getId()
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "You are not a member of this conversation"
            );
        }

        if (message.isDeletedForEveryone() || message.isExpired()) {
            throw new IllegalArgumentException("Message is already deleted or expired");
        }

        boolean alreadyHidden =
                hiddenMessageRepository.existsByMessage_IdAndUser_Id(
                        messageId,
                        currentUser.getId()
                );

        if (!alreadyHidden) {

            MessageHiddenForUser hidden =
                    new MessageHiddenForUser();

            hidden.setMessage(message);
            hidden.setUser(currentUser);

            hiddenMessageRepository.save(hidden);
        }
    }

    // =====================================
    // DELETE MESSAGE FOR EVERYONE
    // =====================================

    @Transactional
    public MessageResponse deleteMessageForEveryone(
            String email,
            Long messageId) {

        if (messageId == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        User currentUser = getUser(email);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found"
                        )
                );

        if (!memberRepository.existsByConversation_IdAndUser_Id(message.getConversation().getId(), currentUser.getId())) {
            throw new IllegalArgumentException("You are not a member of this conversation");
        }
        if (!message.getSender().getId().equals(currentUser.getId())) {
            throw new IllegalArgumentException("Only the sender can delete this message for everyone");
        }

        if (message.isDeletedForEveryone() || message.isExpired()) {
            throw new IllegalArgumentException("Message is already deleted or expired");
        }

        message.setDeletedForEveryone(true);

        // Remove original content from the stored message
        message.setContent("This message was deleted");
        attachmentRepository.findByMessage_Id(messageId).forEach(attachment -> {
            try { fileStorageService.delete(attachment.getStorageKey()); } catch (RuntimeException ignored) { }
        });
        attachmentRepository.deleteByMessage_Id(messageId);
        reactionRepository.deleteByMessage_Id(messageId);

        Message updated = messageRepository.save(message);

        return toMessageResponse(updated);
    }

    @Transactional
    public MessageResponse markMessageDelivered(
            String email,
            Long messageId) {

        if (messageId == null) {
            throw new IllegalArgumentException(
                    "Message id is required"
            );
        }

        User receiver = getUser(email);

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found"
                        )
                );

        Long conversationId = message.getConversation().getId();

        boolean isMember =
                memberRepository.existsByConversation_IdAndUser_Id(
                        conversationId,
                        receiver.getId()
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "You are not a member of this conversation"
            );
        }

        if (message.getSender().getId().equals(receiver.getId())) {
            throw new IllegalArgumentException(
                    "Sender cannot acknowledge own message"
            );
        }

        if (message.getStatus() == MessageStatus.SENT) {
            message.setStatus(MessageStatus.DELIVERED);
            message.setDeliveredAt(LocalDateTime.now());

            message = messageRepository.save(message);
        }

        return toMessageResponse(message);
    }

    // =====================================
    // MARK ALL INCOMING MESSAGES AS READ
    // =====================================

    @Transactional
    public List<MessageResponse> markConversationRead(
            String email,
            Long conversationId) {

        if (conversationId == null) {
            throw new IllegalArgumentException(
                    "Conversation id is required"
            );
        }

        User reader = getUser(email);

        boolean isMember =
                memberRepository.existsByConversation_IdAndUser_Id(
                        conversationId,
                        reader.getId()
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "You are not a member of this conversation"
            );
        }

        List<Message> incomingMessages =
                messageRepository.findByConversation_IdOrderBySentAtAsc(conversationId);

        return incomingMessages.stream()
                .filter(message ->
                        !message.getSender().getId().equals(reader.getId())
                )
                .filter(message ->
                        message.getStatus() != MessageStatus.READ
                )
                .map(message -> {

                    if (message.getDeliveredAt() == null) {
                        message.setDeliveredAt(LocalDateTime.now());
                    }

                    message.setStatus(MessageStatus.READ);
                    message.setReadAt(LocalDateTime.now());

                    return toMessageResponse(messageRepository.save(message));
                })
                .toList();
    }

    // =====================================
    // GET MESSAGE SENDER EMAIL
    // =====================================

    @Transactional(readOnly = true)
    public String getMessageSenderEmail(Long messageId) {

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found"
                        )
                );

        return message.getSender().getEmail();
    }

    // =====================================
    // GET MESSAGE CONVERSATION ID
    // =====================================

    @Transactional(readOnly = true)
    public Long getMessageConversationId(Long messageId) {

        Message message = messageRepository.findById(messageId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Message not found"
                        )
                );

        return message.getConversation().getId();
    }

    // =====================================
    // CONVERT MESSAGE TO RESPONSE
    // =====================================

    private MessageResponse toMessageResponse(Message message) {

        String content = message.isExpired() ? "This message has expired"
                : (message.isDeletedForEveryone() ? "This message was deleted" : message.getContent());

        Message reply = message.getReplyToMessage();
        List<MessageReaction> allReactions = reactionRepository.findByMessage_Id(message.getId());
        List<MessageReactionSummary> reactions = allReactions.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        MessageReaction::getEmoji, java.util.LinkedHashMap::new,
                        java.util.stream.Collectors.toList()))
                .entrySet().stream()
                .map(entry -> new MessageReactionSummary(entry.getKey(), entry.getValue().size()))
                .toList();

        return new MessageResponse(
                message.getId(),
                message.getSender().getId(),
                message.getSender().getName(),
                content,
                message.getSentAt(),
                message.getStatus(),
                message.getDeliveredAt(),
                message.getReadAt(),
                message.getEditedAt(),
                message.isDeletedForEveryone(),
                reply == null ? null : reply.getId(),
                reply == null ? null : (reply.isExpired() ? "This message has expired"
                        : (reply.isDeletedForEveryone() ? "This message was deleted" : reply.getContent())),
                message.isForwarded(),
                message.getForwardedFromMessageId(),
                reactions,
                (message.isExpired() || message.isDeletedForEveryone()) ? List.of() : attachmentRepository.findByMessage_Id(message.getId()).stream()
                        .map(this::toAttachmentResponse).toList(),
                message.isExpired(),
                message.getExpiresAt()
        );
    }

    @Transactional(readOnly = true)
    public void validateConversationMember(String email, Long conversationId) {
        requireConversationMember(email, conversationId);
    }

    @Transactional(readOnly = true)
    public List<String> getOtherMemberEmails(String email, Long conversationId) {
        User current = requireConversationMember(email, conversationId);
        return memberRepository.findByConversation_Id(conversationId).stream()
                .map(ConversationMember::getUser)
                .filter(user -> !user.getId().equals(current.getId()))
                .map(User::getEmail).toList();
    }

    // =====================================
    // GET OTHER CONVERSATION MEMBER EMAIL
    // =====================================

    @Transactional(readOnly = true)
    public String getOtherMemberEmail(
            String email,
            Long conversationId) {

        User currentUser = getUser(email);

        boolean isMember =
                memberRepository.existsByConversation_IdAndUser_Id(
                        conversationId,
                        currentUser.getId()
                );

        if (!isMember) {
            throw new IllegalArgumentException(
                    "You are not a member of this conversation"
            );
        }

        List<ConversationMember> members =
                memberRepository.findByConversation_Id(conversationId);

        User other = members.stream()
                .map(ConversationMember::getUser)
                .filter(user -> !user.getId().equals(currentUser.getId()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Other conversation member not found"));
        if (privacyService.isBlocked(currentUser.getId(), other.getId())) {
            throw new IllegalArgumentException("Typing status is unavailable because one user has blocked the other");
        }
        return other.getEmail();
    }

    // =====================================
    // GET CURRENT USER NAME
    // =====================================

    @Transactional(readOnly = true)
    public Long getUserId(String email) { return getUser(email).getId(); }

    @Transactional(readOnly = true)
    public String getUserName(String email) {
        return getUser(email).getName();
    }

    // =====================================
    // HELPER METHODS
    // =====================================

    private User getUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "User not found"
                        )
                );
    }

    private ConversationResponse buildConversationResponse(
            Conversation conversation,
            User otherUser,
            User currentUser) {

        Message lastMessage =
                messageRepository
                        .findTopByConversation_IdOrderBySentAtDesc(
                                conversation.getId()
                        )
                        .orElse(null);

        ConversationUserSetting setting = getOrCreateSettings(currentUser, conversation);
        boolean clearedPreview = lastMessage != null && setting.getClearedAt() != null
                && !lastMessage.getSentAt().isAfter(setting.getClearedAt());
        String lastMessageContent = null;
        if (lastMessage != null && !clearedPreview) {
            lastMessageContent = lastMessage.isExpired() ? "This message has expired"
                    : (lastMessage.isDeletedForEveryone() ? "This message was deleted" : lastMessage.getContent());
        }

        return new ConversationResponse(
                conversation.getId(),
                otherUser.getId(),
                otherUser.getName(),
                otherUser.getConnectId(),
                lastMessageContent,
                lastMessage != null && !clearedPreview
                        ? lastMessage.getSentAt()
                        : null,
                conversation.getCreatedAt(),
                conversation.getType(),
                conversation.getName(),
                memberRepository.findByConversation_Id(conversation.getId()).size(),
                memberRepository.findByConversation_IdAndUser_Id(conversation.getId(), currentUser.getId())
                        .map(ConversationMember::getRole).orElse("MEMBER"),
                setting.isArchived(), setting.isPinned(), setting.isMuted()
        );
    }
}
