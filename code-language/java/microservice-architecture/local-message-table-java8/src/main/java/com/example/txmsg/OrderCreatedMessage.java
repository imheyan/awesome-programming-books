package com.example.txmsg;

/**
 * ????????????
 */
public class OrderCreatedMessage implements TransactionMessage {
    public static final String BIZ = "order_created";

    private final String orderId;
    private final String userId;
    private final long amountFen;

    public OrderCreatedMessage(String orderId, String userId, long amountFen) {
        this.orderId = orderId;
        this.userId = userId;
        this.amountFen = amountFen;
    }

    public String getOrderId() {
        return orderId;
    }

    public String getUserId() {
        return userId;
    }

    public long getAmountFen() {
        return amountFen;
    }

    @Override
    public String toTxMsgBiz() {
        return BIZ;
    }
}
