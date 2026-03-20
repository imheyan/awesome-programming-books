package com.example.txmsg;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * ???????????
 * 1. ???????? Producer
 * 2. ?????????????
 * 3. ??????????????
 * 4. ????????
 */
public class TransactionMessageHelper {

    private final TransactionMessageStorage storage;
    private final DbTransactionHelper transactionHelper;
    private final Map<String, TransactionMessageProducer<? extends TransactionMessage>> producerMap =
        new ConcurrentHashMap<String, TransactionMessageProducer<? extends TransactionMessage>>();
    private final ScheduledExecutorService scheduler =
        Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread thread = new Thread(r, "tx-message-retry-thread");
                thread.setDaemon(true);
                return thread;
            }
        });
    private final ThreadLocal<PendingBatch> pendingBatchHolder = new ThreadLocal<PendingBatch>();

    public TransactionMessageHelper(TransactionMessageStorage storage, DbTransactionHelper transactionHelper) {
        this.storage = Objects.requireNonNull(storage, "storage ????");
        this.transactionHelper = Objects.requireNonNull(transactionHelper, "transactionHelper ????");
    }

    public void registerProducer(TransactionMessageProducer<? extends TransactionMessage> producer) {
        Objects.requireNonNull(producer, "producer ????");
        producerMap.put(producer.getBiz(), producer);
    }

    public void addMessage(TransactionMessage message) {
        Objects.requireNonNull(message, "message ????");
        assertProducerExists(message.toTxMsgBiz());

        if (!transactionHelper.isInTransaction()) {
            persistAndPublishImmediately(message);
            return;
        }

        PendingBatch pendingBatch = pendingBatchHolder.get();
        if (pendingBatch == null) {
            pendingBatch = new PendingBatch();
            pendingBatchHolder.set(pendingBatch);
            registerTransactionHooks(pendingBatch);
        }
        pendingBatch.messages.add(message);
    }

    public void scanAndResend(int limit) {
        List<TransactionMessageRecord> records = storage.queryOldest(limit);
        publishAndDeleteSuccess(records);
    }

    public void startRetryScheduler(long initialDelaySeconds, long periodSeconds, int batchSize) {
        scheduler.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                try {
                    scanAndResend(batchSize);
                } catch (Exception ignore) {
                    // ??????????????????
                }
            }
        }, initialDelaySeconds, periodSeconds, TimeUnit.SECONDS);
    }

    public void shutdown() {
        scheduler.shutdown();
    }

    private void registerTransactionHooks(final PendingBatch pendingBatch) {
        transactionHelper.registerBeforeCommit(new Runnable() {
            @Override
            public void run() {
                List<NewTransactionMessage> toInsert = new ArrayList<NewTransactionMessage>(pendingBatch.messages.size());
                for (TransactionMessage message : pendingBatch.messages) {
                    toInsert.add(toNewTransactionMessage(message));
                }
                pendingBatch.persistedRecords = storage.batchInsert(toInsert);
            }
        });

        transactionHelper.registerAfterCommit(new Runnable() {
            @Override
            public void run() {
                try {
                    publishAndDeleteSuccess(pendingBatch.persistedRecords);
                } finally {
                    pendingBatchHolder.remove();
                }
            }
        });

        transactionHelper.registerAfterRollback(new Runnable() {
            @Override
            public void run() {
                pendingBatchHolder.remove();
            }
        });
    }

    private void persistAndPublishImmediately(TransactionMessage message) {
        List<NewTransactionMessage> toInsert = Collections.singletonList(toNewTransactionMessage(message));
        List<TransactionMessageRecord> inserted = storage.batchInsert(toInsert);
        publishAndDeleteSuccess(inserted);
    }

    private NewTransactionMessage toNewTransactionMessage(TransactionMessage message) {
        String biz = message.toTxMsgBiz();
        String payload = serialize(message);
        return new NewTransactionMessage(biz, payload);
    }

    private String serialize(TransactionMessage message) {
        @SuppressWarnings("unchecked")
        TransactionMessageProducer<TransactionMessage> producer =
            (TransactionMessageProducer<TransactionMessage>) producerMap.get(message.toTxMsgBiz());
        if (producer == null) {
            throw new IllegalStateException("??? biz ??? Producer: " + message.toTxMsgBiz());
        }
        return producer.serialize(message);
    }

    private void publishAndDeleteSuccess(List<TransactionMessageRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }
        List<Long> successIds = new ArrayList<Long>(records.size());
        for (TransactionMessageRecord record : records) {
            if (publishOne(record) && record.getId() > 0L) {
                successIds.add(record.getId());
            }
        }
        storage.deleteByIds(successIds);
    }

    private boolean publishOne(TransactionMessageRecord record) {
        @SuppressWarnings("unchecked")
        TransactionMessageProducer<TransactionMessage> producer =
            (TransactionMessageProducer<TransactionMessage>) producerMap.get(record.getBiz());
        if (producer == null) {
            return false;
        }
        return producer.tryPublish(record.getMessage());
    }

    private void assertProducerExists(String biz) {
        if (!producerMap.containsKey(biz)) {
            throw new IllegalStateException("??? biz ??? Producer: " + biz);
        }
    }

    private static final class PendingBatch {
        private final List<TransactionMessage> messages = new ArrayList<TransactionMessage>();
        private List<TransactionMessageRecord> persistedRecords = Collections.emptyList();
    }
}
