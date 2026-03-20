package com.example.txmsg;

/**
 * ????????????????
 *
 * @param <T> ????
 */
public abstract class TransactionMessageProducer<T extends TransactionMessage> {
    private final String biz;
    private final MessageTransformer<T> transformer;

    protected TransactionMessageProducer(String biz, MessageTransformer<T> transformer) {
        this.biz = biz;
        this.transformer = transformer;
    }

    public String biz() {
        return biz;
    }

    public final String serialize(T message) {
        return transformer.serialize(message);
    }

    public final T deserialize(String rawMessage) {
        return transformer.deserialize(rawMessage);
    }

    @SuppressWarnings("unchecked")
    final String serializeMessage(TransactionMessage message) {
        if (!biz.equals(message.toTxMsgBiz())) {
            throw new IllegalArgumentException("?? biz ? Producer ???: " + message.toTxMsgBiz());
        }
        return serialize((T) message);
    }

    final void publishByRawMessage(String rawMessage) throws Exception {
        T msg = deserialize(rawMessage);
        publish(msg);
    }

    /**
     * ???? MQ ???
     */
    protected abstract void publish(T message) throws Exception;
}
