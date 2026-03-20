package com.example.txmsg;

import java.sql.Timestamp;

/**
 * ????????????
 */
public class TransactionMessageRecord {

    private final long id;
    private final String biz;
    private final String message;
    private final Timestamp dbCreateTime;
    private final Timestamp dbUpdateTime;

    public TransactionMessageRecord(long id,
                                    String biz,
                                    String message,
                                    Timestamp dbCreateTime,
                                    Timestamp dbUpdateTime) {
        this.id = id;
        this.biz = biz;
        this.message = message;
        this.dbCreateTime = dbCreateTime;
        this.dbUpdateTime = dbUpdateTime;
    }

    public long getId() {
        return id;
    }

    public String getBiz() {
        return biz;
    }

    public String getMessage() {
        return message;
    }

    public Timestamp getDbCreateTime() {
        return dbCreateTime;
    }

    public Timestamp getDbUpdateTime() {
        return dbUpdateTime;
    }
}
