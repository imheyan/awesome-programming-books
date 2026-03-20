package com.example.txmsg;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * ????????????????????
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

    private final DataSource dataSource;
    private final ThreadLocal<TransactionContext> contextHolder = new ThreadLocal<TransactionContext>();

    public DbTransactionHelper(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource ????");
    }

    public void executeInTransaction(TransactionalRunnable runnable) {
        withTransaction(new TransactionalSupplier<Void>() {
            @Override
            public Void get() throws Exception {
                runnable.run();
                return null;
            }
        });
    }

    public <T> T withTransaction(TransactionalSupplier<T> supplier) {
        Objects.requireNonNull(supplier, "supplier ????");
        TransactionContext existing = contextHolder.get();
        if (existing != null) {
            return executeNested(existing, supplier);
        }
        return executeOutermost(supplier);
    }

    public boolean isInTransaction() {
        return contextHolder.get() != null;
    }

    public void registerBeforeCommit(Runnable runnable) {
        if (runnable == null) {
            return;
        }
        TransactionContext context = contextHolder.get();
        if (context == null) {
            runnable.run();
            return;
        }
        context.beforeCommitCallbacks.add(runnable);
    }

    public void registerAfterCommit(Runnable runnable) {
        if (runnable == null) {
            return;
        }
        TransactionContext context = contextHolder.get();
        if (context == null) {
            runnable.run();
            return;
        }
        context.afterCommitCallbacks.add(runnable);
    }

    public void registerAfterRollback(Runnable runnable) {
        if (runnable == null) {
            return;
        }
        TransactionContext context = contextHolder.get();
        if (context == null) {
            return;
        }
        context.afterRollbackCallbacks.add(runnable);
    }

    Connection currentConnection() {
        TransactionContext context = contextHolder.get();
        return context == null ? null : context.connection;
    }

    private <T> T executeNested(TransactionContext context, TransactionalSupplier<T> supplier) {
        context.depth++;
        try {
            return supplier.get();
        } catch (Exception ex) {
            context.rollbackOnly = true;
            throw wrapException(ex);
        } finally {
            context.depth--;
        }
    }

    private <T> T executeOutermost(TransactionalSupplier<T> supplier) {
        Connection connection = null;
        TransactionContext context = null;
        try {
            connection = dataSource.getConnection();
            connection.setAutoCommit(false);
            context = new TransactionContext(connection);
            contextHolder.set(context);

            T result;
            try {
                result = supplier.get();
            } catch (Exception ex) {
                context.rollbackOnly = true;
                throw wrapException(ex);
            }

            if (context.rollbackOnly) {
                rollback(connection, context);
                throw new IllegalStateException("?????? rollbackOnly");
            }

            runCallbacks(context.beforeCommitCallbacks);
            connection.commit();
            runCallbacks(context.afterCommitCallbacks);
            return result;
        } catch (RuntimeException ex) {
            rollbackIfNeeded(connection, context);
            throw ex;
        } catch (SQLException ex) {
            rollbackIfNeeded(connection, context);
            throw new RuntimeException("??????", ex);
        } finally {
            closeQuietly(connection);
            contextHolder.remove();
        }
    }

    private void rollbackIfNeeded(Connection connection, TransactionContext context) {
        if (connection == null) {
            return;
        }
        rollback(connection, context);
    }

    private void rollback(Connection connection, TransactionContext context) {
        try {
            connection.rollback();
        } catch (SQLException ignore) {
            // ???????????????
        }
        if (context != null) {
            runCallbacks(context.afterRollbackCallbacks);
        }
    }

    private void runCallbacks(List<Runnable> callbacks) {
        for (Runnable callback : callbacks) {
            callback.run();
        }
    }

    private void closeQuietly(Connection connection) {
        if (connection == null) {
            return;
        }
        try {
            connection.close();
        } catch (SQLException ignore) {
            // ??????
        }
    }

    private RuntimeException wrapException(Exception ex) {
        return ex instanceof RuntimeException ? (RuntimeException) ex : new RuntimeException(ex);
    }

    private static final class TransactionContext {
        private final Connection connection;
        private int depth = 1;
        private boolean rollbackOnly;
        private final List<Runnable> beforeCommitCallbacks = new ArrayList<Runnable>();
        private final List<Runnable> afterCommitCallbacks = new ArrayList<Runnable>();
        private final List<Runnable> afterRollbackCallbacks = new ArrayList<Runnable>();

        private TransactionContext(Connection connection) {
            this.connection = connection;
        }
    }
}
