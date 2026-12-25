package com.connectly.connectly.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="conversation_pinned_messages", uniqueConstraints=@UniqueConstraint(name="uk_pinned_conversation_message", columnNames={"conversation_id","message_id"}))
public class ConversationPinnedMessage {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="conversation_id", nullable=false) private Conversation conversation;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="message_id", nullable=false) private Message message;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="pinned_by_user_id", nullable=false) private User pinnedBy;
 @Column(nullable=false, updatable=false) private LocalDateTime pinnedAt;
 @PrePersist void create(){pinnedAt=LocalDateTime.now();}
 public Long getId(){return id;} public Conversation getConversation(){return conversation;} public void setConversation(Conversation c){conversation=c;} public Message getMessage(){return message;} public void setMessage(Message m){message=m;} public User getPinnedBy(){return pinnedBy;} public void setPinnedBy(User u){pinnedBy=u;} public LocalDateTime getPinnedAt(){return pinnedAt;}
}
