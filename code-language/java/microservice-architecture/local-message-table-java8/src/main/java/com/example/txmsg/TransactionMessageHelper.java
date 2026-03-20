package com.example.txmsg;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ??????????
 * 1. ????????? Producer?
 * 2. ?????????????
 * 3. ????????????
 * 4. ??????????????
 */
public class TransactionMessageHelper {
    private static final Logger LOGGER = Logger.getLogger(TransactionMessageHelper.class.getName());

    private final DbTransactionHelper dbTransactionHelper;
    private final TransactionMessageStorage storage;
    private final Map<String, TransactionMessageProducer<? extends TransactionMessage>> producerMap;
    private ScheduledExecutorService scheduler;

    public TransactionMessageHelper(DbTransactionHelper dbTransactionHelper, TransactionMessageStorage storage) {
        this.dbTransactionHelper = dbTransactionHelper;
        this.storage = storage;
        this.producerMap = new ConcurrentHashMap<String, TransactionMessageProducer<? extends TransactionMessage>>();
    }

    public void registerProducer(TransactionMessageProducer<? extends TransactionMessage> producer) {
        TransactionMessageProducer<? extends TransactionMessage> old = producerMap.putIfAbsent(producer.biz(), producer);
        if (old != null) {
            throw new IllegalStateException("???? producer, biz=" + producer.biz());
        }
    }

    /**
     * ?????????????????????????
     */
    public void addMessage(TransactionMessage message) {
        if (!dbTransactionHelper.isTransactionActive()) {
            throw new IllegalStateException("addMessage ???????????");
        }

        String biz = message.toTxMsgBiz();
        TransactionMessageProducer<? extends TransactionMessage> producer = producerMap.get(biz);
        if (producer == null) {
            throw new IllegalStateException("????? producer, biz=" + biz);
        }

        Connection connection = dbTransactionHelper.requireCurrentConnection();
        String rawMessage = producer.serializeMessage(message);

        final long messageId;
        try {
            messageId = storage.insert(connection, biz, rawMessage);
        } catch (SQLException e) {
            throw new RuntimeException("?????????", e);
        }

        // ????????????????
        dbTransactionHelper.registerAfterCommit(new Runnable() {
            @Override
            public void run() {
                tryPublishAndDelete(messageId, biz, rawMessage);
            }
        });
    }

    /**
     * ??????????????????
     */
    public void scanAndRetry(int batchSize) {
        List<TransactionMessageRecord> pending;
        try {
            pending = storage.listPending(batchSize);
        } catch (SQLException e) {
            throw new RuntimeException("?????????", e);
        }

        for (TransactionMessageRecord record : pending) {
            tryPublishAndDelete(record.getId(), record.getBiz(), record.getMessage());
        }
    }

    public synchronized void startScheduler(final int batchSize, long interval, TimeUnit unit) {
        if (scheduler != null) {
            return;
        }
        scheduler = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "tx-message-retry-scheduler");
                t.setDaemon(true);
                return t;
            }
        });

        scheduler.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                try {
                    scanAndRetry(batchSize);
                } catch (Exception e) {
                    LOGGER.log(Level.WARNING, "???????????", e);
                }
            }
        }, interval, interval, unit);
    }

    public synchronized void stopScheduler() {
        if (scheduler == null) {
            return;
        }
        scheduler.shutdown();
        scheduler = null;
    }

    private void tryPublishAndDelete(long id, String biz, String rawMessage) {
        TransactionMessageProducer<? extends TransactionMessage> producer = producerMap.get(biz);
        if (producer == null) {
            LOGGER.warning("?????????? producer, biz=" + biz + ", id=" + id);
            return;
        }

        try {
            producer.publishByRawMessage(rawMessage);
            storage.deleteById(id);
        } catch (Exception e) {
            // ???????????????
            LOGGER.log(Level.WARNING, "????????????, id=" + id + ", biz=" + biz, e);
        }
    }
}
