package com.usc.route66;

public class Message {
    public static final String SENT_BY_USER = "user";
    public static final String SENT_BY_BOT = "bot";

    private String text;
    private String sentBy;

    public Message(String text, String sentBy) {
        this.text = text;
        this.sentBy = sentBy;
    }

    public String getText() {
        return text;
    }

    public void setText(String text) {
        this.text = text;
    }

    public String getSentBy() {
        return sentBy;
    }

    public void setSentBy(String sentBy) {
        this.sentBy = sentBy;
    }
}
