package com.example.txmsg;

/**
 * ????????????????????
 * ????????? JSON?Jackson/Gson ???
 */
public class OrderCreatedMessageTransformer implements MessageTransformer<OrderCreatedMessage> {
    private static final String SEP = "\\|";

    @Override
    public String serialize(OrderCreatedMessage message) {
        return message.getOrderId() + "|" + message.getUserId() + "|" + message.getAmountFen();
    }

    @Override
    public OrderCreatedMessage deserialize(String rawMessage) {
        String[] arr = rawMessage.split(SEP, -1);
        if (arr.length != 3) {
            throw new IllegalArgumentException("??????: " + rawMessage);
        }
        return new OrderCreatedMessage(arr[0], arr[1], Long.parseLong(arr[2]));
    }
}
