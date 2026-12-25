
package com.connectly.connectly.dto;

public class EditMessageRequest {

    private Long messageId;
    private String content;

    public EditMessageRequest() {
    }

    public EditMessageRequest(Long messageId, String content) {
        this.messageId = messageId;
        this.content = content;
    }

    public Long getMessageId() {
        return messageId;
    }

    public void setMessageId(Long messageId) {
        this.messageId = messageId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }
}
