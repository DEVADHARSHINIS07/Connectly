
package com.connectly.connectly.dto;

public class MessageChangeEvent {

    private String action;
    private Long conversationId;
    private Long messageId;
    private MessageResponse message;

    public MessageChangeEvent() {
    }

    public MessageChangeEvent(
            String action,
            Long conversationId,
            Long messageId,
            MessageResponse message) {

        this.action = action;
        this.conversationId = conversationId;
        this.messageId = messageId;
        this.message = message;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public Long getConversationId() {
        return conversationId;
    }

    public void setConversationId(Long conversationId) {
        this.conversationId = conversationId;
    }

    public Long getMessageId() {
        return messageId;
    }

    public void setMessageId(Long messageId) {
        this.messageId = messageId;
    }

    public MessageResponse getMessage() {
        return message;
    }

    public void setMessage(MessageResponse message) {
        this.message = message;
    }
}
