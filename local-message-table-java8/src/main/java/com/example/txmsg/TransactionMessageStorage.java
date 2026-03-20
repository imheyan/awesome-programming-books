package com.example.txmsg;

import java.util.List;

/**
 * ??????????
 */
public interface TransactionMessageStorage {

    List<TransactionMessageRecord> batchInsert(List<NewTransactionMessage> messages);

    List<TransactionMessageRecord> queryOldest(int limit);

    int deleteByIds(List<Long> ids);
}
