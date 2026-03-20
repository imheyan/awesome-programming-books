package com.example.txmsg;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.concurrent.TimeUnit;

/**
 * ???????
 * 1. ????????????? addMessage?
 * 2. ?????????????
 * 3. ???????????? scanAndRetry ?????
 */
public class DemoUsage {

    public static void main(String[] args) {
        // ???????????????????? MySQL??
        DataSource dataSource = new SimpleDriverManagerDataSource(
                "jdbc:mysql://127.0.0.1:3306/demo?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai",
                "root",
                "root"
        );

        DbTransactionHelper dbTransactionHelper = new DbTransactionHelper(dataSource);
        TransactionMessageStorage storage = new JdbcTransactionMessageStorage(dataSource);
        TransactionMessageHelper messageHelper = new TransactionMessageHelper(dbTransactionHelper, storage);
        messageHelper.registerProducer(new OrderCreatedMessageProducer());

        dbTransactionHelper.doInTransactionWithoutResult(new DbTransactionHelper.TransactionalRunnable() {
            @Override
            public void run() throws Exception {
                Connection connection = dbTransactionHelper.requireCurrentConnection();

                // ???? SQL??????????????????????
                String sql = "INSERT INTO `order`(order_id, user_id, amount_fen) VALUES(?, ?, ?)";
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    ps.setString(1, "O20260320001");
                    ps.setString(2, "U10086");
                    ps.setLong(3, 12800L);
                    ps.executeUpdate();
                }

                // ?????????????????????? MQ?
                messageHelper.addMessage(new OrderCreatedMessage("O20260320001", "U10086", 12800L));
            }
        });

        // ???????????
        messageHelper.startScheduler(100, 5, TimeUnit.SECONDS);
    }
}
