package com.example.txmsg.demo;

import com.example.txmsg.DbTransactionHelper;
import com.example.txmsg.DbTransactionMessageStorage;
import com.example.txmsg.TransactionMessageHelper;
import com.example.txmsg.TransactionMessageStorage;

import javax.sql.DataSource;

/**
 * ?????Java 8??
 */
public class DemoUsage {

    public static void main(String[] args) {
        DataSource dataSource = new SimpleDriverManagerDataSource(
            "jdbc:mysql://127.0.0.1:3306/demo?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai",
            "root",
            "root"
        );

        DbTransactionHelper dbTransactionHelper = new DbTransactionHelper(dataSource);
        TransactionMessageStorage storage = new DbTransactionMessageStorage(dataSource, dbTransactionHelper);
        TransactionMessageHelper messageHelper = new TransactionMessageHelper(storage, dbTransactionHelper);
        messageHelper.registerProducer(new OrderCreatedMessageProducer());

        // ??????????????????????
        messageHelper.startRetryScheduler(10, 10, 100);

        dbTransactionHelper.executeInTransaction(new DbTransactionHelper.TransactionalRunnable() {
            @Override
            public void run() throws Exception {
                // 1) ????????????
                // 2) ??????????????????????? IO
                messageHelper.addMessage(new OrderCreatedMessage(1001L, 2001L, 9999L));
                messageHelper.addMessage(new OrderCreatedMessage(1002L, 2002L, 19999L));
            }
        });
    }
}
