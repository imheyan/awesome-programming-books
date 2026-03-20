package com.example.txmsg.demo;

import com.example.txmsg.MessageTransformer;
import com.example.txmsg.TransactionMessageProducer;

/**
 * ???? Producer ???
 */
public class OrderCreatedMessageProducer extends TransactionMessageProducer<OrderCreatedMessage> {

    public OrderCreatedMessageProducer() {
        super(OrderCreatedMessage.BIZ, new OrderCreatedMessageTransformer());
    }

    @Override
    protected void publish(OrderCreatedMessage message) {
        // ??????? MQ ??????? RocketMQ/Kafka?
        System.out.println("[MQ] ????: " + message);
    }

    private static class OrderCreatedMessageTransformer implements MessageTransformer<OrderCreatedMessage> {

        @Override
        public String serialize(OrderCreatedMessage message) {
            return message.getOrderId() + "," + message.getUserId() + "," + message.getAmountFen();
        }

        @Override
        public OrderCreatedMessage deserialize(String payload) {
            String[] parts = payload.split(",");
            if (parts.length != 3) {
                throw new IllegalArgumentException("?? payload: " + payload);
            }
            return new OrderCreatedMessage(
                Long.parseLong(parts[0]),
                Long.parseLong(parts[1]),
                Long.parseLong(parts[2])
            );
        }
    }
}
