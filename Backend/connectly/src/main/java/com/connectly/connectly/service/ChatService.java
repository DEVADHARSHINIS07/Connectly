
package com.connectly.connectly.service;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;
import com.connectly.connectly.dto.MessageReactionSummary;
import com.connectly.connectly.dto.PagedMessagesResponse;
import com.connectly.connectly.dto.AttachmentResponse;
import com.connectly.connectly.dto.CreateGroupRequest;
import com.connectly.connectly.dto.GroupMemberResponse;
import com.connectly.connectly.dto.PresenceMemberResponse;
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
import com.connectly.connectly.entity.MessageRecipientReceipt;
import com.connectly.connectly.entity.User;

import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.ConversationRepository;
import com.connectly.connectly.repository.MessageRepository;
import com.connectly.connectly.repository.MessageHiddenForUserRepository;
import com.connectly.connectly.repository.UserRepository;
import com.connectly.connectly.repository.MessageReactionRepository;
import com.connectly.connectly.repository.MessageAttachmentRepository;
import com.connectly.connectly.repository.ConversationUserSettingRepository;
import com.connectly.connectly.repository.MessageRecipientReceiptRepository;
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
    private final MessageRecipientReceiptRepository receiptRepository;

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
            MessageRecipientReceiptRepository receiptRepository) {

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
        this.receiptRepository = receiptRepository;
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
                .filter(s -> s.isArchived() && s.getDeletedAt() == null)
                .map(s -> {
                    Conversation c = s.getConversation();
                    List<ConversationMember> members = memberRepository.findByConversation_Id(c.getId());
                    boolean group = "GROUP".equalsIgnoreCase(c.getType());
                    User other = group ? null : members.stream().map(ConversationMember::getUser)
                            .filter(u -> !u.getId().equals(user.getId())).findFirst().orElse(null);
                    Message last = messageRepository.findTopByConversation_IdOrderBySentAtDesc(c.getId()).orElse(null);
                    boolean clearedPreview = last != null && s.getClearedAt() != null && !last.getSentAt().isAfter(s.getClearedAt());
                    String lastContent = last == null || clearedPreview ? null : (last.isExpired() ? "This message has expired"
                            : (last.isDeletedForEveryone() ? "This message was deleted" : last.getContent()));
                    return new ConversationResponse(c.getId(), other == null ? null : other.getId(),
                            group ? c.getName() : other.getName(), other == null ? null : other.getConnectId(),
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
        return memberships.stream().map(membership -> {
            Conversation conversation = membership.getConversation();
            List<ConversationMember> members = memberRepository.findByConversation_Id(conversation.getId());
            ConversationUserSetting setting = findSettingsOrDefault(currentUser, conversation);
            if (setting.getDeletedAt() != null || setting.isArchived()) return null;
            boolean group = "GROUP".equalsIgnoreCase(conversation.getType());
            User otherUser = group ? null : members.stream().map(ConversationMember::getUser)
                    .filter(user -> !user.getId().equals(currentUser.getId())).findFirst()
                    .orElseThrow(() -> new IllegalStateException("Conversation member not found"));
            Message lastMessage = messageRepository.findTopByConversation_IdOrderBySentAtDesc(conversation.getId()).orElse(null);
            boolean clearedPreview = lastMessage != null && setting.getClearedAt() != null
                    && !lastMessage.getSentAt().isAfter(setting.getClearedAt());
            String lastContent = lastMessage == null || clearedPreview ? null : (lastMessage.isExpired()
                    ? "This message has expired" : (lastMessage.isDeletedForEveryone()
                    ? "This message was deleted" : lastMessage.getContent()));
            return new ConversationResponse(conversation.getId(), otherUser == null ? null : otherUser.getId(),
                    group ? conversation.getName() : otherUser.getName(),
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
    public ConversationResponse createGroup(String email, String name, List<Long> memberIds) {
        User creator = getUser(email);
        if (name == null || name.isBlank() || name.trim().length() > 100) {
            throw new IllegalArgumentException("Group name must contain 1 to 100 characters");
        }
        long additionalMembers = memberIds == null ? 0 : memberIds.stream()
                .filter(id -> id != null && !id.equals(creator.getId())).distinct().count();
        if (additionalMembers < 1) throw new IllegalArgumentException("A group must have at least two members including you");
        Conversation group = new Conversation();
        group.setType("GROUP");
        group.setName(name.trim());
        Conversation saved = conversationRepository.save(group);
        ConversationMember admin = new ConversationMember();
        admin.setConversation(saved);
        admin.setUser(creator);
        admin.setRole("ADMIN");
        memberRepository.save(admin);
        if (memberIds != null) {
            for (Long memberId : memberIds.stream().filter(id -> id != null && !id.equals(creator.getId())).distinct().toList()) {
                User member = userRepository.findById(memberId)
                        .orElseThrow(() -> new IllegalArgumentException("Group member not found: " + memberId));
                ConversationMember membership = new ConversationMember();
                membership.setConversation(saved);
                membership.setUser(member);
                membership.setRole("MEMBER");
                memberRepository.save(membership);
            }
        }
        return buildGroupResponse(saved, creator);
    }

    @Transactional
    public ConversationResponse renameGroup(String email, Long conversationId, String name) {
        Conversation group = requireGroupAdmin(email, conversationId);
        if (name == null || name.isBlank() || name.trim().length() > 100) {
            throw new IllegalArgumentException("Group name must contain 1 to 100 characters");
        }
        group.setName(name.trim());
        User current = getUser(email);
        return buildGroupResponse(conversationRepository.save(group), current);
    }

    @Transactional
    public GroupMemberResponse addGroupMember(String email, Long conversationId, Long userId) {
        Conversation conversation = requireGroupAdmin(email, conversationId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (memberRepository.existsByConversation_IdAndUser_Id(conversationId, userId)) {
            throw new IllegalArgumentException("User is already a group member");
        }
        ConversationMember member = new ConversationMember();
        member.setConversation(conversation);
        member.setUser(user);
        member.setRole("MEMBER");
        ConversationMember saved = memberRepository.save(member);
        return toGroupMemberResponse(saved);
    }

    @Transactional
    public void removeGroupMember(String email, Long conversationId, Long userId) {
        requireGroupAdmin(email, conversationId);
        ConversationMember target = memberRepository.findByConversation_IdAndUser_Id(conversationId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Group member not found"));
        if ("ADMIN".equals(target.getRole())) {
            long admins = memberRepository.findByConversation_Id(conversationId).stream()
                    .filter(m -> "ADMIN".equals(m.getRole())).count();
            if (admins <= 1) throw new IllegalArgumentException("Cannot remove the last group admin");
        }
        memberRepository.delete(target);
        receiptRepository.deleteByUserAndConversation(userId, conversationId);
        messageRepository.findByConversation_IdOrderBySentAtAsc(conversationId).forEach(this::recomputeGroupMessageStatus);
    }

    @Transactional
    public GroupMemberResponse updateGroupRole(String email, Long conversationId, Long userId, String role) {
        requireGroupAdmin(email, conversationId);
        if (role == null || !(role.equalsIgnoreCase("ADMIN") || role.equalsIgnoreCase("MEMBER"))) {
            throw new IllegalArgumentException("Role must be ADMIN or MEMBER");
        }
        ConversationMember target = memberRepository.findByConversation_IdAndUser_Id(conversationId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Group member not found"));
        if ("ADMIN".equals(target.getRole()) && "MEMBER".equalsIgnoreCase(role)) {
            long admins = memberRepository.findByConversation_Id(conversationId).stream()
                    .filter(m -> "ADMIN".equals(m.getRole())).count();
            if (admins <= 1) throw new IllegalArgumentException("A group must retain at least one admin");
        }
        target.setRole(role.toUpperCase());
        return toGroupMemberResponse(memberRepository.save(target));
    }

    @Transactional(readOnly = true)
    public List<GroupMemberResponse> getGroupMembers(String email, Long conversationId) {
        requireConversationMember(email, conversationId);
        if (!isGroup(conversationId)) throw new IllegalArgumentException("Conversation is not a group");
        return memberRepository.findByConversation_Id(conversationId).stream().map(this::toGroupMemberResponse).toList();
    }

    private Conversation requireGroupAdmin(String email, Long conversationId) {
        User user = requireConversationMember(email, conversationId);
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new IllegalArgumentException("Conversation not found"));
        if (!"GROUP".equalsIgnoreCase(conversation.getType())) throw new IllegalArgumentException("Conversation is not a group");
        ConversationMember membership = memberRepository.findByConversation_IdAndUser_Id(conversationId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Group membership not found"));
        if (!"ADMIN".equals(membership.getRole())) throw new IllegalArgumentException("Only group admins can perform this action");
        return conversation;
    }

    private boolean isGroup(Long conversationId) {
        return conversationRepository.findById(conversationId)
                .map(c -> "GROUP".equalsIgnoreCase(c.getType())).orElse(false);
    }

    private GroupMemberResponse toGroupMemberResponse(ConversationMember member) {
        User user = member.getUser();
        return new GroupMemberResponse(user.getId(), user.getName(), user.getConnectId(), member.getRole(), member.getJoinedAt());
    }

    private ConversationResponse buildGroupResponse(Conversation conversation, User currentUser) {
        List<ConversationMember> members = memberRepository.findByConversation_Id(conversation.getId());
        ConversationMember myMembership = members.stream().filter(m -> m.getUser().getId().equals(currentUser.getId())).findFirst().orElseThrow();
        Message last = messageRepository.findTopByConversation_IdOrderBySentAtDesc(conversation.getId()).orElse(null);
        ConversationUserSetting setting = getOrCreateSettings(currentUser, conversation);
        boolean clearedPreview = last != null && setting.getClearedAt() != null && !last.getSentAt().isAfter(setting.getClearedAt());
        return new ConversationResponse(conversation.getId(), null, conversation.getName(), null,
                last == null || clearedPreview ? null : (last.isExpired() ? "This message has expired" : (last.isDeletedForEveryone() ? "This message was deleted" : last.getContent())),
                last == null || clearedPreview ? null : last.getSentAt(), conversation.getCreatedAt(), "GROUP", conversation.getName(), members.size(), myMembership.getRole(),
                setting.isArchived(), setting.isPinned(), setting.isMuted());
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
        if (isGroup(conversationId)) return;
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

        if (content.length() > 4000) {
            throw new IllegalArgumentException(
                    "Message is too long (max 4000 characters)"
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
        if ("GROUP".equalsIgnoreCase(conversation.getType())) {
            createGroupReceipts(saved);
        }

        conversation.setLastMessageAt(saved.getSentAt());
        conversationRepository.save(conversation);

        return toMessageResponse(saved);
    }

    @Transactional
    public MessageResponse forwardMessage(String email, Long messageId, Long targetConversationId) {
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
        forwarded.setContent(original.getContent());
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
            if ("GROUP".equalsIgnoreCase(targetConversation.getType())) createGroupReceipts(saved);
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
            String requestedType, String caption) {
        User sender = requireConversationMember(email, conversationId);
        ensureConversationNotDeleted(sender, conversationId);
        ensureDirectMessagingAllowed(sender, conversationId);
        String type = requestedType == null ? "DOCUMENT" : requestedType.trim().toUpperCase();
        if (!List.of("IMAGE", "VIDEO", "DOCUMENT", "AUDIO", "VOICE").contains(type)) {
            throw new IllegalArgumentException("Unsupported attachment type");
        }
        if (caption != null && caption.length() > 4000) throw new IllegalArgumentException("Caption is too long");
        FileStorageService.StoredFile stored = fileStorageService.store(file);
        boolean categoryMatches = switch (type) {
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
            if ("GROUP".equalsIgnoreCase(conversation.getType())) createGroupReceipts(savedMessage);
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

        if (newContent.length() > 4000) {
            throw new IllegalArgumentException(
                    "Message is too long (max 4000 characters)"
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

    private void createGroupReceipts(Message message) {
        if (!receiptRepository.findByMessage_Id(message.getId()).isEmpty()) return;
        List<ConversationMember> members = memberRepository.findByConversation_Id(message.getConversation().getId());
        for (ConversationMember member : members) {
            User recipient = member.getUser();
            if (recipient.getId().equals(message.getSender().getId())) continue;
            if (receiptRepository.findByMessage_IdAndUser_Id(message.getId(), recipient.getId()).isEmpty()) {
                MessageRecipientReceipt receipt = new MessageRecipientReceipt();
                receipt.setMessage(message); receipt.setUser(recipient); receipt.setStatus(MessageStatus.SENT);
                receiptRepository.save(receipt);
            }
        }
    }

    private void recomputeGroupMessageStatus(Message message) {
        List<MessageRecipientReceipt> receipts = receiptRepository.findByMessage_Id(message.getId());
        if (receipts.isEmpty()) return;
        boolean allDelivered = receipts.stream().allMatch(r -> r.getStatus() == MessageStatus.DELIVERED || r.getStatus() == MessageStatus.READ);
        boolean allRead = receipts.stream().allMatch(r -> r.getStatus() == MessageStatus.READ);
        if (allRead) {
            message.setStatus(MessageStatus.READ);
            message.setReadAt(receipts.stream().map(MessageRecipientReceipt::getReadAt).filter(java.util.Objects::nonNull).max(LocalDateTime::compareTo).orElse(LocalDateTime.now()));
            message.setDeliveredAt(receipts.stream().map(MessageRecipientReceipt::getDeliveredAt).filter(java.util.Objects::nonNull).max(LocalDateTime::compareTo).orElse(LocalDateTime.now()));
        } else if (allDelivered) {
            message.setStatus(MessageStatus.DELIVERED);
            message.setDeliveredAt(receipts.stream().map(MessageRecipientReceipt::getDeliveredAt).filter(java.util.Objects::nonNull).max(LocalDateTime::compareTo).orElse(LocalDateTime.now()));
        } else {
            message.setStatus(MessageStatus.SENT);
        }
        messageRepository.save(message);
    }

    // =====================================
    // MARK ONE MESSAGE AS DELIVERED
    // =====================================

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

        if (isGroup(conversationId)) {
            createGroupReceipts(message);
            MessageRecipientReceipt receipt = receiptRepository.findByMessage_IdAndUser_Id(messageId, receiver.getId())
                    .orElseThrow(() -> new IllegalArgumentException("Recipient receipt not found"));
            if (receipt.getStatus() == MessageStatus.SENT) {
                receipt.setStatus(MessageStatus.DELIVERED);
                receipt.setDeliveredAt(LocalDateTime.now());
                receiptRepository.save(receipt);
            }
            recomputeGroupMessageStatus(message);
        } else if (message.getStatus() == MessageStatus.SENT) {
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

        if (isGroup(conversationId)) {
            return incomingMessages.stream()
                    .filter(message -> !message.getSender().getId().equals(reader.getId()))
                    .map(message -> {
                        createGroupReceipts(message);
                        MessageRecipientReceipt receipt = receiptRepository.findByMessage_IdAndUser_Id(message.getId(), reader.getId()).orElseThrow();
                        if (receipt.getStatus() != MessageStatus.READ) {
                            if (receipt.getDeliveredAt() == null) receipt.setDeliveredAt(LocalDateTime.now());
                            receipt.setStatus(MessageStatus.READ);
                            receipt.setReadAt(LocalDateTime.now());
                            receiptRepository.save(receipt);
                            recomputeGroupMessageStatus(message);
                        }
                        return toMessageResponse(message);
                    }).toList();
        }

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
    public boolean isGroupConversation(Long conversationId) { return isGroup(conversationId); }

    @Transactional(readOnly = true)
    public List<PresenceMemberResponse> getGroupPresence(String email, Long conversationId) {
        User viewer = requireConversationMember(email, conversationId);
        return memberRepository.findByConversation_Id(conversationId).stream()
                .map(ConversationMember::getUser)
                .map(user -> {
                    boolean self = user.getId().equals(viewer.getId());
                    boolean blocked = !self && privacyService.isBlocked(viewer.getId(), user.getId());
                    boolean showOnline = self || (!blocked && privacyService.canSeeOnline(user.getId()));
                    boolean showLastSeen = self || (!blocked && privacyService.canSeeLastSeen(user.getId()));
                    return new PresenceMemberResponse(user.getId(), user.getName(),
                            self || (showOnline && user.isOnline()),
                            showLastSeen ? user.getLastSeen() : null);
                }).toList();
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
