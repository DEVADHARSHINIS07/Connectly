package com.connectly.connectly.service;

import com.connectly.connectly.dto.PinnedMessageResponse;
import com.connectly.connectly.entity.*;
import com.connectly.connectly.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class PinnedMessageService {
 private final UserRepository users; private final MessageRepository messages; private final ConversationMemberRepository members; private final ConversationPinnedMessageRepository pins; private final ChatService chat;
 public PinnedMessageService(UserRepository users,MessageRepository messages,ConversationMemberRepository members,ConversationPinnedMessageRepository pins,ChatService chat){this.users=users;this.messages=messages;this.members=members;this.pins=pins;this.chat=chat;}
 @Transactional public PinnedMessageResponse pin(String email,Long messageId){User user=users.findByEmail(email).orElseThrow();Message message=messages.findById(messageId).orElseThrow(()->new IllegalArgumentException("Message not found"));Long cid=message.getConversation().getId();if(!members.existsByConversation_IdAndUser_Id(cid,user.getId()))throw new IllegalArgumentException("You are not a conversation member");if(message.isDeletedForEveryone() || message.isExpired())throw new IllegalArgumentException("Deleted or expired messages cannot be pinned");ConversationPinnedMessage pin=pins.findByConversation_IdAndMessage_Id(cid,messageId).orElseGet(()->{ConversationPinnedMessage p=new ConversationPinnedMessage();p.setConversation(message.getConversation());p.setMessage(message);p.setPinnedBy(user);return pins.save(p);});return response(pin);}
 @Transactional public void unpin(String email,Long messageId){User user=users.findByEmail(email).orElseThrow();Message message=messages.findById(messageId).orElseThrow(()->new IllegalArgumentException("Message not found"));Long cid=message.getConversation().getId();if(!members.existsByConversation_IdAndUser_Id(cid,user.getId()))throw new IllegalArgumentException("You are not a conversation member");ConversationPinnedMessage pin=pins.findByConversation_IdAndMessage_Id(cid,messageId).orElseThrow(()->new IllegalArgumentException("Message is not pinned"));ConversationMember membership=members.findByConversation_IdAndUser_Id(cid,user.getId()).orElseThrow();if(!pin.getPinnedBy().getId().equals(user.getId())&&!("ADMIN".equals(membership.getRole())))throw new IllegalArgumentException("Only the user who pinned this message or a group admin can unpin it");pins.delete(pin);}
 @Transactional(readOnly=true) public List<PinnedMessageResponse> list(String email,Long conversationId){User user=users.findByEmail(email).orElseThrow();if(!members.existsByConversation_IdAndUser_Id(conversationId,user.getId()))throw new IllegalArgumentException("You are not a conversation member");return pins.findByConversation_IdOrderByPinnedAtDesc(conversationId).stream().map(this::response).toList();}
 private PinnedMessageResponse response(ConversationPinnedMessage p){return new PinnedMessageResponse(p.getMessage().getId(),p.getMessage().getContent(),p.getMessage().getSentAt(),p.getPinnedBy().getId(),p.getPinnedBy().getName(),p.getPinnedAt());}
}
