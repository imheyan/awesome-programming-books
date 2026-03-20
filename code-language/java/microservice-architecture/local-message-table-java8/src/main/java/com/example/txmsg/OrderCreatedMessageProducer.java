package com.example.txmsg;

import java.util.logging.Logger;

/**
 * ?? Producer???????? MQ ???
 */
public class OrderCreatedMessageProducer extends TransactionMessageProducer<OrderCreatedMessage> {
    private static final Logger LOGGER = Logger.getLogger(OrderCreatedMessageProducer.class.getName());

    public OrderCreatedMessageProducer() {
        super(OrderCreatedMessage.BIZ, new OrderCreatedMessageTransformer());
    }

    @Override
    protected void publish(OrderCreatedMessage message) {
        // ???????????? MQ ??????
        LOGGER.info("????????: orderId=" + message.getOrderId()
                + ", userId=" + message.getUserId()
                + ", amountFen=" + message.getAmountFen());
    }
}
