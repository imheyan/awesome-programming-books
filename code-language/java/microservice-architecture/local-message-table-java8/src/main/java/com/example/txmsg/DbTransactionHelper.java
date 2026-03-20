package com.example.txmsg;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * ???? JDBC ?????????????
 * <p>
 * ????????????????????????????????
 */
public class DbTransactionHelper {

    @FunctionalInterface
    public interface TransactionalSupplier<T> {
        T get() throws Exception;
    }

    @FunctionalInterface
    public interface TransactionalRunnable {
        void run() throws Exception;
    }

    private static final class TransactionContext {
        private final Connection connection;
        private int depth;
        private boolean rollbackOnly;
        private final List<Runnable> afterCommitHooks;
        private final List<Runnable> afterCompletionHooks;

        private TransactionContext(Connection connection) {
            this.connection = connection;
            this.depth = 1;
            this.rollbackOnly = false;
            this.afterCommitHooks = new ArrayList<Runnable>();
            this.afterCompletionHooks = new ArrayList<Runnable>();
        }
    }

    private final DataSource dataSource;
    private final ThreadLocal<TransactionContext> contextThreadLocal;

    public DbTransactionHelper(DataSource dataSource) {
        this.dataSource = dataSource;
        this.contextThreadLocal = new ThreadLocal<TransactionContext>();
    }

    public <T> T doInTransaction(TransactionalSupplier<T> action) {
        TransactionContext existing = contextThreadLocal.get();
        if (existing != null) {
            existing.depth++;
            try {
                return action.get();
            } catch (Exception e) {
                existing.rollbackOnly = true;
                throw new RuntimeException("????????????????", e);
            } finally {
                existing.depth--;
            }
        }

        Connection connection = null;
        boolean committed = false;
        TransactionContext context = null;
        try {
            connection = dataSource.getConnection();
            connection.setAutoCommit(false);
            context = new TransactionContext(connection);
            contextThreadLocal.set(context);

            T result = action.get();
            if (context.rollbackOnly) {
                rollbackQuietly(connection);
                throw new IllegalStateException("??????????????");
            }

            connection.commit();
            committed = true;
            runHooks(context.afterCommitHooks);
            return result;
        } catch (Exception e) {
            rollbackQuietly(connection);
            throw new RuntimeException("??????", e);
        } finally {
            if (context != null) {
                runHooks(context.afterCompletionHooks);
            }
            contextThreadLocal.remove();
            closeQuietly(connection);
        }
    }

    public void doInTransactionWithoutResult(TransactionalRunnable action) {
        doInTransaction(new TransactionalSupplier<Void>() {
            @Override
            public Void get() throws Exception {
                action.run();
                return null;
            }
        });
    }

    public Connection requireCurrentConnection() {
        TransactionContext context = contextThreadLocal.get();
        if (context == null) {
            throw new IllegalStateException("??????????????? doInTransaction");
        }
        return context.connection;
    }

    public boolean isTransactionActive() {
        return contextThreadLocal.get() != null;
    }

    public void setRollbackOnly() {
        TransactionContext context = contextThreadLocal.get();
        if (context == null) {
            throw new IllegalStateException("?????????????????");
        }
        context.rollbackOnly = true;
    }

    public void registerAfterCommit(Runnable runnable) {
        TransactionContext context = contextThreadLocal.get();
        if (context == null) {
            throw new IllegalStateException("??????????????? afterCommit ??");
        }
        context.afterCommitHooks.add(runnable);
    }

    public void registerAfterCompletion(Runnable runnable) {
        TransactionContext context = contextThreadLocal.get();
        if (context == null) {
            throw new IllegalStateException("??????????????? afterCompletion ??");
        }
        context.afterCompletionHooks.add(runnable);
    }

    private static void runHooks(List<Runnable> hooks) {
        for (Runnable hook : hooks) {
            try {
                hook.run();
            } catch (Exception ignore) {
                // ?????????????????????
            }
        }
    }

    private static void rollbackQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.rollback();
        } catch (SQLException ignore) {
            // ignore
        }
    }

    private static void closeQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignore) {
            // ignore
        }
    }
}
