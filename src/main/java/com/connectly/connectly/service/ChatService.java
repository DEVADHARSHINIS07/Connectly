package com.connectly.connectly.service;

import com.connectly.connectly.dto.ConversationResponse;
import com.connectly.connectly.dto.MessageResponse;

import com.connectly.connectly.entity.Conversation;
import com.connectly.connectly.entity.ConversationMember;
import com.connectly.connectly.entity.Message;
import com.connectly.connectly.entity.MessageStatus;
import com.connectly.connectly.entity.User;

import com.connectly.connectly.repository.ConversationMemberRepository;
import com.connectly.connectly.repository.ConversationRepository;
import com.connectly.connectly.repository.MessageRepository;
import com.connectly.connectly.repository.UserRepository;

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

    public ChatService(
            UserRepository userRepository,
            ConversationRepository conversationRepository,
            ConversationMemberRepository memberRepository,
            MessageRepository messageRepository) {

        this.userRepository = userRepository;
        this.conversationRepository = conversationRepository;
        this.memberRepository = memberRepository;
        this.messageRepository = messageRepository;
    }

    // =====================================
    // GET ALL CONVERSATIONS
    // =====================================

    @Transactional(readOnly = true)
    public List<ConversationResponse> getConversations(String email) {

        User currentUser = getUser(email);

        List<ConversationMember> memberships =
                memberRepository.findByUser_Id(currentUser.getId());

        return memberships.stream()
                .map(membership -> {

                    Conversation conversation = membership.getConversation();

                    List<ConversationMember> members =
                            memberRepository.findByConversation_Id(
                                    conversation.getId()
                            );

                    User otherUser = members.stream()
                            .map(ConversationMember::getUser)
                            .filter(user ->
                                    !user.getId().equals(currentUser.getId())
                            )
                            .findFirst()
                            .orElseThrow(() ->
                                    new IllegalStateException(
                                            "Conversation member not found"
                                    )
                            );

                    Message lastMessage =
                            messageRepository
                                    .findTopByConversation_IdOrderBySentAtDesc(
                                            conversation.getId()
                                    )
                                    .orElse(null);

                    return new ConversationResponse(
                            conversation.getId(),
                            otherUser.getId(),
                            otherUser.getName(),
                            otherUser.getConnectId(),
                            lastMessage != null
                                    ? lastMessage.getContent()
                                    : null,
                            lastMessage != null
                                    ? lastMessage.getSentAt()
                                    : null,
                            conversation.getCreatedAt()
                    );
                })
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

        List<Conversation> existingConversations =
                memberRepository.findSharedConversations(
                        currentUser.getId(),
                        receiver.getId()
                );

        if (!existingConversations.isEmpty()) {
            Conversation existing = existingConversations.get(0);

            return buildConversationResponse(existing, receiver);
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

        return buildConversationResponse(savedConversation, receiver);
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

        return messageRepository
                .findByConversation_IdOrderBySentAtAsc(conversationId)
                .stream()
                .map(message -> new MessageResponse(
                        message.getId(),
                        message.getSender().getId(),
                        message.getSender().getName(),
                        message.getContent(),
                        message.getSentAt(),
                        message.getStatus(),
                        message.getDeliveredAt(),
                        message.getReadAt()
                ))
                .toList();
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

    @Transactional
    public MessageResponse saveMessage(
            String email,
            Long conversationId,
            String content) {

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

        Message saved = messageRepository.save(message);

        conversation.setLastMessageAt(saved.getSentAt());
        conversationRepository.save(conversation);

        return new MessageResponse(
                saved.getId(),
                sender.getId(),
                sender.getName(),
                saved.getContent(),
                saved.getSentAt(),
                saved.getStatus(),
                saved.getDeliveredAt(),
                saved.getReadAt()
        );
    }

    // =====================================
    // MARK ONE MESSAGE AS DELIVERED
    // =====================================

    @Transactional
    public MessageResponse markMessageDelivered(String email, Long messageId) {

        if (messageId == null) {
            throw new IllegalArgumentException("Message id is required");
        }

        User receiver = getUser(email);
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));

        Long conversationId = message.getConversation().getId();
        boolean isMember = memberRepository.existsByConversation_IdAndUser_Id(
                conversationId, receiver.getId());

        if (!isMember) {
            throw new IllegalArgumentException("You are not a member of this conversation");
        }

        if (message.getSender().getId().equals(receiver.getId())) {
            throw new IllegalArgumentException("Sender cannot acknowledge own message");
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
    public List<MessageResponse> markConversationRead(String email, Long conversationId) {

        if (conversationId == null) {
            throw new IllegalArgumentException("Conversation id is required");
        }

        User reader = getUser(email);
        boolean isMember = memberRepository.existsByConversation_IdAndUser_Id(
                conversationId, reader.getId());

        if (!isMember) {
            throw new IllegalArgumentException("You are not a member of this conversation");
        }

        List<Message> incomingMessages = messageRepository
                .findByConversation_IdOrderBySentAtAsc(conversationId);

        return incomingMessages.stream()
                .filter(message -> !message.getSender().getId().equals(reader.getId()))
                .filter(message -> message.getStatus() != MessageStatus.READ)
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

    @Transactional(readOnly = true)
    public String getMessageSenderEmail(Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        return message.getSender().getEmail();
    }

    @Transactional(readOnly = true)
    public Long getMessageConversationId(Long messageId) {
        Message message = messageRepository.findById(messageId)
                .orElseThrow(() -> new IllegalArgumentException("Message not found"));
        return message.getConversation().getId();
    }

    private MessageResponse toMessageResponse(Message message) {
        return new MessageResponse(
                message.getId(),
                message.getSender().getId(),
                message.getSender().getName(),
                message.getContent(),
                message.getSentAt(),
                message.getStatus(),
                message.getDeliveredAt(),
                message.getReadAt()
        );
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

        return members.stream()
                .map(ConversationMember::getUser)
                .filter(user ->
                        !user.getId().equals(currentUser.getId())
                )
                .map(User::getEmail)
                .findFirst()
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Other conversation member not found"
                        )
                );
    }

    // =====================================
    // GET CURRENT USER NAME
    // =====================================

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
            User otherUser) {

        Message lastMessage =
                messageRepository
                        .findTopByConversation_IdOrderBySentAtDesc(
                                conversation.getId()
                        )
                        .orElse(null);

        return new ConversationResponse(
                conversation.getId(),
                otherUser.getId(),
                otherUser.getName(),
                otherUser.getConnectId(),
                lastMessage != null
                        ? lastMessage.getContent()
                        : null,
                lastMessage != null
                        ? lastMessage.getSentAt()
                        : null,
                conversation.getCreatedAt()
        );
    }
}
