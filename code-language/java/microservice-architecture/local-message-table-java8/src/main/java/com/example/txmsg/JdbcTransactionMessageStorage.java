package com.example.txmsg;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * ?? JDBC ? transaction_message ?????
 */
public class JdbcTransactionMessageStorage implements TransactionMessageStorage {
    private final DataSource dataSource;

    public JdbcTransactionMessageStorage(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @Override
    public long insert(Connection connection, String biz, String message) throws SQLException {
        String sql = "INSERT INTO transaction_message(biz, message) VALUES(?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, biz);
            ps.setString(2, message);
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }
        throw new SQLException("?? transaction_message ????????");
    }

    @Override
    public List<TransactionMessageRecord> listPending(int limit) throws SQLException {
        String sql = "SELECT id, biz, message, dbctime, dbutime " +
                "FROM transaction_message ORDER BY id ASC LIMIT ?";
        List<TransactionMessageRecord> records = new ArrayList<TransactionMessageRecord>();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    records.add(new TransactionMessageRecord(
                            rs.getLong("id"),
                            rs.getString("biz"),
                            rs.getString("message"),
                            rs.getTimestamp("dbctime"),
                            rs.getTimestamp("dbutime")
                    ));
                }
            }
        }
        return records;
    }

    @Override
    public void deleteById(long id) throws SQLException {
        String sql = "DELETE FROM transaction_message WHERE id = ?";
        try (Connection connection = dataSource.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        }
    }
}
