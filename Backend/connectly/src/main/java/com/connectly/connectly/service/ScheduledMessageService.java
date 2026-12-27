package com.connectly.connectly.service;

import com.connectly.connectly.dto.*;
import com.connectly.connectly.entity.*;
import com.connectly.connectly.repository.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ScheduledMessageService {
 private final ScheduledMessageRepository scheduled; private final UserRepository users;
 private final ConversationRepository conversations; private final ConversationMemberRepository members;
 private final ChatService chat; private final SimpMessagingTemplate messaging;
 private final CryptoPolicyService cryptoPolicy;
 public ScheduledMessageService(ScheduledMessageRepository scheduled, UserRepository users, ConversationRepository conversations, ConversationMemberRepository members, ChatService chat, SimpMessagingTemplate messaging, CryptoPolicyService cryptoPolicy){this.cryptoPolicy=cryptoPolicy;this.scheduled=scheduled;this.users=users;this.conversations=conversations;this.members=members;this.chat=chat;this.messaging=messaging;}
 @Transactional public ScheduledMessageResponse schedule(String email, ScheduleMessageRequest request){
  User sender=users.findByEmail(email).orElseThrow(()->new IllegalArgumentException("User not found"));
  if(request==null||request.conversationId()==null)throw new IllegalArgumentException("Conversation id is required");
  if(request.content()==null||request.content().isBlank())throw new IllegalArgumentException("Message content is required");
  if(request.scheduledAt()==null||request.scheduledAt().isBefore(LocalDateTime.now().plusMinutes(1))||request.scheduledAt().isAfter(LocalDateTime.now().plusDays(30)))throw new IllegalArgumentException("Scheduled time must be between 1 minute and 30 days from now");
  if(!members.existsByConversation_IdAndUser_Id(request.conversationId(),sender.getId()))throw new IllegalArgumentException("You are not a member of this conversation");
  chat.validateCanSend(email, request.conversationId());
  cryptoPolicy.checkText(request.content().trim(), sender.getId(), request.conversationId());
  ScheduledMessage item=new ScheduledMessage();item.setConversation(conversations.findById(request.conversationId()).orElseThrow());item.setSender(sender);item.setContent(request.content().trim());item.setScheduledAt(request.scheduledAt());return response(scheduled.save(item));
 }
 @Transactional(readOnly=true) public List<ScheduledMessageResponse> list(String email){User user=users.findByEmail(email).orElseThrow();return scheduled.findBySender_IdOrderByScheduledAtAsc(user.getId()).stream().map(this::response).toList();}
 @Transactional public void cancel(String email,Long id){User user=users.findByEmail(email).orElseThrow();ScheduledMessage item=scheduled.findByIdAndSender_Id(id,user.getId()).orElseThrow(()->new IllegalArgumentException("Scheduled message not found"));if(!"PENDING".equals(item.getStatus()))throw new IllegalArgumentException("Only pending scheduled messages can be cancelled");item.setStatus("CANCELLED");}
 @Scheduled(fixedDelay=15000) public void processDueMessages(){
  List<ScheduledMessage> due=scheduled.findByStatusAndScheduledAtLessThanEqualOrderByScheduledAtAsc("PENDING",LocalDateTime.now());
  for (ScheduledMessage item : due) {
   MessageResponse sent;
   try {
    sent = chat.saveMessage(item.getSender().getEmail(), item.getConversation().getId(), item.getContent());
   } catch (RuntimeException ex) {
    item.setStatus("FAILED");
    scheduled.save(item);
    continue;
   }
   item.setStatus("SENT");
   item.setSentMessageId(sent.id());
   scheduled.save(item);
   try { messaging.convertAndSend("/topic/conversations/" + item.getConversation().getId(), sent); }
   catch (RuntimeException ignored) { /* Message is persisted; delivery status remains SENT. */ }
  }
 }
 private ScheduledMessageResponse response(ScheduledMessage s){return new ScheduledMessageResponse(s.getId(),s.getConversation().getId(),s.getContent(),s.getScheduledAt(),s.getStatus(),s.getSentMessageId());}
}
