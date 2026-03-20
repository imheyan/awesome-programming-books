package com.example.txmsg;

import java.util.Objects;

/**
 * ???? Producer ????????????????
 *
 * @param <T> ????
 */
public abstract class TransactionMessageProducer<T extends TransactionMessage> {

    private final String biz;
    private final MessageTransformer<T> transformer;

    protected TransactionMessageProducer(String biz, MessageTransformer<T> transformer) {
        this.biz = Objects.requireNonNull(biz, "biz ????");
        this.transformer = Objects.requireNonNull(transformer, "transformer ????");
    }

    public String getBiz() {
        return biz;
    }

    public final String serialize(T message) {
        Objects.requireNonNull(message, "message ????");
        if (!biz.equals(message.toTxMsgBiz())) {
            throw new IllegalArgumentException("?? biz ? Producer biz ???");
        }
        return transformer.serialize(message);
    }

    public final T deserialize(String payload) {
        return transformer.deserialize(payload);
    }

    public final boolean tryPublish(String payload) {
        try {
            publish(deserialize(payload));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    /**
     * ??? MQ ???????????
     */
    protected abstract void publish(T message) throws Exception;
}
