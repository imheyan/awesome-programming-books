package com.example.txmsg.demo;

import com.example.txmsg.TransactionMessage;

/**
 * ??????????????
 */
public class OrderCreatedMessage implements TransactionMessage {

    public static final String BIZ = "order_created";

    private final long orderId;
    private final long userId;
    private final long amountFen;

    public OrderCreatedMessage(long orderId, long userId, long amountFen) {
        this.orderId = orderId;
        this.userId = userId;
        this.amountFen = amountFen;
    }

    @Override
    public String toTxMsgBiz() {
        return BIZ;
    }

    public long getOrderId() {
        return orderId;
    }

    public long getUserId() {
        return userId;
    }

    public long getAmountFen() {
        return amountFen;
    }

    @Override
    public String toString() {
        return "OrderCreatedMessage{" +
            "orderId=" + orderId +
            ", userId=" + userId +
            ", amountFen=" + amountFen +
            '}';
    }
}
