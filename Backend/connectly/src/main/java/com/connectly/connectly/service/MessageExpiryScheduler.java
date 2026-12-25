package com.connectly.connectly.service;

import com.connectly.connectly.dto.MessageChangeEvent;
import com.connectly.connectly.entity.Message;
import com.connectly.connectly.repository.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;

@Service
public class MessageExpiryScheduler {
 private final MessageRepository messages; private final MessageAttachmentRepository attachments; private final MessageReactionRepository reactions; private final FileStorageService storage; private final SimpMessagingTemplate messaging;
 public MessageExpiryScheduler(MessageRepository messages,MessageAttachmentRepository attachments,MessageReactionRepository reactions,FileStorageService storage,SimpMessagingTemplate messaging){this.messages=messages;this.attachments=attachments;this.reactions=reactions;this.storage=storage;this.messaging=messaging;}
 @Scheduled(fixedDelay=10000) @Transactional public void expireMessages(){
  for(Message message:messages.findByExpiresAtLessThanEqual(LocalDateTime.now())){Long id=message.getId();Long cid=message.getConversation().getId();attachments.findByMessage_Id(id).forEach(a->{try{storage.delete(a.getStorageKey());}catch(RuntimeException ignored){}});attachments.deleteByMessage_Id(id);reactions.deleteByMessage_Id(id);message.setExpired(true);message.setContent("This message has expired");message.setExpiresAt(null);messages.save(message);try{messaging.convertAndSend("/topic/conversations/"+cid,new MessageChangeEvent("EXPIRED",cid,id,null));}catch(RuntimeException ignored){/* Expiry is persisted even if no socket is available. */}}
 }
}
