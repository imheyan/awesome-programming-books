package com.example.txmsg;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * JDBC ?????????
 */
public class DbTransactionMessageStorage implements TransactionMessageStorage {

    private static final String INSERT_SQL =
        "INSERT INTO transaction_message (biz, message) VALUES (?, ?)";

    private static final String QUERY_SQL =
        "SELECT id, biz, message, dbctime, dbutime " +
            "FROM transaction_message ORDER BY id ASC LIMIT ?";

    private final DataSource dataSource;
    private final DbTransactionHelper transactionHelper;

    public DbTransactionMessageStorage(DataSource dataSource, DbTransactionHelper transactionHelper) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource ????");
        this.transactionHelper = Objects.requireNonNull(transactionHelper, "transactionHelper ????");
    }

    @Override
    public List<TransactionMessageRecord> batchInsert(List<NewTransactionMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return Collections.emptyList();
        }
        return withConnection(new ConnectionCallback<List<TransactionMessageRecord>>() {
            @Override
            public List<TransactionMessageRecord> call(Connection connection) throws SQLException {
                List<TransactionMessageRecord> inserted = new ArrayList<TransactionMessageRecord>(messages.size());
                try (PreparedStatement statement =
                         connection.prepareStatement(INSERT_SQL, Statement.RETURN_GENERATED_KEYS)) {
                    for (NewTransactionMessage message : messages) {
                        statement.setString(1, message.getBiz());
                        statement.setString(2, message.getMessage());
                        statement.addBatch();
                    }
                    statement.executeBatch();
                    try (ResultSet generatedKeys = statement.getGeneratedKeys()) {
                        int index = 0;
                        while (generatedKeys.next() && index < messages.size()) {
                            NewTransactionMessage source = messages.get(index++);
                            inserted.add(new TransactionMessageRecord(
                                generatedKeys.getLong(1),
                                source.getBiz(),
                                source.getMessage(),
                                null,
                                null
                            ));
                        }
                    }
                }
                if (inserted.size() < messages.size()) {
                    // Some JDBC drivers do not return all generated keys for batch inserts.
                    // Fallback to retry-only records (id = -1), so scan task can resend later.
                    for (int i = inserted.size(); i < messages.size(); i++) {
                        NewTransactionMessage source = messages.get(i);
                        inserted.add(new TransactionMessageRecord(-1L, source.getBiz(), source.getMessage(), null, null));
                    }
                }
                return inserted;
            }
        });
    }

    @Override
    public List<TransactionMessageRecord> queryOldest(int limit) {
        if (limit <= 0) {
            return Collections.emptyList();
        }
        return withConnection(new ConnectionCallback<List<TransactionMessageRecord>>() {
            @Override
            public List<TransactionMessageRecord> call(Connection connection) throws SQLException {
                List<TransactionMessageRecord> result = new ArrayList<TransactionMessageRecord>(limit);
                try (PreparedStatement statement = connection.prepareStatement(QUERY_SQL)) {
                    statement.setInt(1, limit);
                    try (ResultSet rs = statement.executeQuery()) {
                        while (rs.next()) {
                            result.add(new TransactionMessageRecord(
                                rs.getLong("id"),
                                rs.getString("biz"),
                                rs.getString("message"),
                                rs.getTimestamp("dbctime"),
                                rs.getTimestamp("dbutime")
                            ));
                        }
                    }
                }
                return result;
            }
        });
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        StringBuilder sql = new StringBuilder("DELETE FROM transaction_message WHERE id IN (");
        for (int i = 0; i < ids.size(); i++) {
            if (i > 0) {
                sql.append(',');
            }
            sql.append('?');
        }
        sql.append(')');
        return withConnection(new ConnectionCallback<Integer>() {
            @Override
            public Integer call(Connection connection) throws SQLException {
                try (PreparedStatement statement = connection.prepareStatement(sql.toString())) {
                    for (int i = 0; i < ids.size(); i++) {
                        statement.setLong(i + 1, ids.get(i));
                    }
                    return statement.executeUpdate();
                }
            }
        });
    }

    private <T> T withConnection(ConnectionCallback<T> callback) {
        Connection currentConnection = transactionHelper.currentConnection();
        if (currentConnection != null) {
            try {
                return callback.call(currentConnection);
            } catch (SQLException ex) {
                throw new RuntimeException("?????????", ex);
            }
        }

        try (Connection connection = dataSource.getConnection()) {
            return callback.call(connection);
        } catch (SQLException ex) {
            throw new RuntimeException("?????????", ex);
        }
    }

    private interface ConnectionCallback<T> {
        T call(Connection connection) throws SQLException;
    }
}
