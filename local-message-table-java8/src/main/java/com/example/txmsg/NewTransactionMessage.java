package com.example.txmsg;

import java.util.Objects;

/**
 * ??????????
 */
public class NewTransactionMessage {

    private final String biz;
    private final String message;

    public NewTransactionMessage(String biz, String message) {
        this.biz = Objects.requireNonNull(biz, "biz ????");
        this.message = Objects.requireNonNull(message, "message ????");
    }

    public String getBiz() {
        return biz;
    }

    public String getMessage() {
        return message;
    }
}
