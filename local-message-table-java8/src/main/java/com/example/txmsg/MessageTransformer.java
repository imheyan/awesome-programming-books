package com.example.txmsg;

/**
 * ??????/???????
 *
 * @param <T> ????
 */
public interface MessageTransformer<T extends TransactionMessage> {

    String serialize(T message);

    T deserialize(String payload);
}
