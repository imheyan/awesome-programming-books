package com.example.txmsg;

/**
 * Marker interface for local message table flow.
 */
public interface TransactionMessage {

    /**
     * Returns message biz key for producer routing.
     */
    String toTxMsgBiz();
}
