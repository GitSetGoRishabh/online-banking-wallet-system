package com.bankapp.dao;

import com.bankapp.model.TransferDraft;
import com.bankapp.util.Passwords;
import java.math.BigDecimal;
import java.sql.*;
import java.util.*;

public final class WalletDao {
    private static final BigDecimal OPENING_CREDIT = new BigDecimal("1000.00");
    private static final BigDecimal MAX_BALANCE = new BigDecimal("9999999999999.99");
    private static final String BENEFICIARIES =
            "SELECT b.id, b.nickname, a.account_number, a.id AS account_id, u.status " +
            "FROM beneficiaries b JOIN accounts a ON a.id=b.account_id " +
            "JOIN users u ON u.id=a.user_id WHERE b.owner_id=?";
    private static final String HISTORY =
            "SELECT t.reference_code, t.created_at, t.kind, t.amount, t.status, t.note, " +
            "s.account_number AS source, d.account_number AS destination FROM transactions t " +
            "LEFT JOIN accounts s ON s.id=t.from_account_id JOIN accounts d ON d.id=t.to_account_id ";
    private final String jdbcUrl;
    private final String dbUser;
    private final String dbPassword;

    public WalletDao(String jdbcUrl, String dbUser, String dbPassword) {
        this.jdbcUrl = jdbcUrl;
        this.dbUser = dbUser;
        this.dbPassword = dbPassword;
    }

    private Connection connect() throws SQLException {
        return DriverManager.getConnection(jdbcUrl, dbUser, dbPassword);
    }

    private static PreparedStatement statement(Connection db, String sql, Object... args) throws SQLException {
        PreparedStatement query = db.prepareStatement(sql);
        try {
            for (int i = 0; i < args.length; i++) {
                query.setObject(i + 1, args[i]);
            }
            return query;
        } catch (SQLException e) {
            query.close();
            throw e;
        }
    }

    private static List<Map<String, Object>> rows(Connection db, String sql, Object... args) throws SQLException {
        try (PreparedStatement query = statement(db, sql, args); ResultSet result = query.executeQuery()) {
            List<Map<String, Object>> rows = new ArrayList<>();
            ResultSetMetaData meta = result.getMetaData();
            while (result.next()) {
                Map<String, Object> row = new LinkedHashMap<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    Object value = meta.getColumnType(i) == Types.TIMESTAMP ? result.getTimestamp(i) : result.getObject(i);
                    row.put(meta.getColumnLabel(i).toLowerCase(Locale.ROOT), value);
                }
                rows.add(row);
            }
            return rows;
        }
    }

    private static Map<String, Object> first(List<Map<String, Object>> rows) {
        return rows.isEmpty() ? Collections.emptyMap() : rows.get(0);
    }

    private static Map<String, Object> one(Connection db, String sql, Object... args) throws SQLException {
        return first(rows(db, sql, args));
    }

    private static int update(Connection db, String sql, Object... args) throws SQLException {
        try (PreparedStatement query = statement(db, sql, args)) {
            return query.executeUpdate();
        }
    }

    public List<Map<String, Object>> read(String sql, Object... args) throws SQLException {
        try (Connection db = connect()) {
            return rows(db, sql, args);
        }
    }

    @FunctionalInterface
    private interface Write<T> {
        T run(Connection db) throws SQLException;
    }

    private <T> T write(Write<T> action) throws SQLException {
        try (Connection db = connect()) {
            db.setAutoCommit(false);
            try {
                if (one(db, "SELECT id FROM wallet_write_lock WHERE id=1 FOR UPDATE").isEmpty()) {
                    throw new SQLException("Wallet schema is incomplete");
                }
                T result = action.run(db);
                db.commit();
                return result;
            } catch (SQLException | RuntimeException error) {
                try {
                    db.rollback();
                } catch (SQLException rollbackError) {
                    error.addSuppressed(rollbackError);
                }
                throw error;
            }
        }
    }

    public Map<String, Object> login(String email) throws SQLException {
        return first(read("SELECT id, password_hash, role, status FROM users WHERE email=?", email));
    }

    public Map<String, Object> user(long id) throws SQLException {
        return first(read("SELECT id, name, email, role, status FROM users WHERE id=?", id));
    }

    public void register(String name, String email, String passwordHash) throws SQLException {
        write(db -> {
            if (!one(db, "SELECT id FROM users WHERE email=?", email).isEmpty()) {
                throw new IllegalArgumentException("That email is already registered.");
            }
            update(db, "INSERT INTO users (name,email,password_hash) VALUES (?,?,?)", name, email, passwordHash);
            long userId = id(one(db, "SELECT id FROM users WHERE email=?", email), "id");
            String number = Passwords.randomHex(8).toUpperCase(Locale.ROOT);
            update(db, "INSERT INTO accounts (user_id,account_number,balance) VALUES (?,?,?)",
                    userId, number, OPENING_CREDIT);
            long accountId = id(account(db, userId), "id");
            record(db, null, accountId, OPENING_CREDIT, "DEMO_CREDIT", "COMPLETED",
                    UUID.randomUUID().toString(), "Opening demo balance");
            return null;
        });
    }

    private static long id(Map<String, Object> row, String key) {
        return ((Number) row.get(key)).longValue();
    }

    private static Map<String, Object> account(Connection db, long userId) throws SQLException {
        return one(db, "SELECT a.*, u.status FROM accounts a JOIN users u ON a.user_id=u.id WHERE a.user_id=?", userId);
    }

    public Map<String, Object> account(long userId) throws SQLException {
        try (Connection db = connect()) {
            return account(db, userId);
        }
    }

    public List<Map<String, Object>> beneficiaries(long userId) throws SQLException {
        return read(BENEFICIARIES + " ORDER BY b.nickname, b.id", userId);
    }

    public Map<String, Object> beneficiary(long userId, long beneficiaryId) throws SQLException {
        return first(read(BENEFICIARIES + " AND b.id=?", userId, beneficiaryId));
    }

    private static void requireActive(Map<String, Object> row) {
        if (!"ACTIVE".equals(row.get("status"))) {
            throw new IllegalArgumentException("This wallet is unavailable.");
        }
    }

    public void saveBeneficiary(long userId, String number, String nickname) throws SQLException {
        write(db -> {
            requireActive(account(db, userId));
            Map<String, Object> target = one(db,
                    "SELECT a.id, a.user_id, u.status FROM accounts a JOIN users u ON u.id=a.user_id WHERE a.account_number=?",
                    number);
            if (target.isEmpty() || id(target, "user_id") == userId || !"ACTIVE".equals(target.get("status"))) {
                throw new IllegalArgumentException("Enter another active wallet’s account number.");
            }
            long targetId = id(target, "id");
            if (!one(db, "SELECT id FROM beneficiaries WHERE owner_id=? AND account_id=?", userId, targetId).isEmpty()) {
                throw new IllegalArgumentException("This wallet is already in your beneficiaries.");
            }
            update(db, "INSERT INTO beneficiaries (owner_id,account_id,nickname) VALUES (?,?,?)", userId, targetId, nickname);
            return null;
        });
    }

    public void removeBeneficiary(long userId, long beneficiaryId) throws SQLException {
        write(db -> {
            requireActive(account(db, userId));
            if (update(db, "DELETE FROM beneficiaries WHERE owner_id=? AND id=?", userId, beneficiaryId) == 0) {
                throw new IllegalArgumentException("Beneficiary not found.");
            }
            return null;
        });
    }

    public void rename(long userId, String name) throws SQLException {
        write(db -> {
            requireActive(account(db, userId));
            update(db, "UPDATE users SET name=? WHERE id=?", name, userId);
            return null;
        });
    }

    public void setBlocked(long userId, boolean blocked) throws SQLException {
        write(db -> {
            update(db, "UPDATE users SET status=? WHERE id=? AND role='CUSTOMER'",
                    blocked ? "BLOCKED" : "ACTIVE", userId);
            return null;
        });
    }

    private static void record(Connection db, Long sender, long recipient, BigDecimal amount,
                               String kind, String status, String reference, String note) throws SQLException {
        update(db, "INSERT INTO transactions (from_account_id,to_account_id,amount,kind,status,reference_code,note) " +
                "VALUES (?,?,?,?,?,?,?)", sender, recipient, amount, kind, status, reference, note);
    }

    public void transfer(long userId, TransferDraft draft) throws SQLException {
        write(db -> {
            Map<String, Object> source = account(db, userId);
            requireActive(source);
            long sender = id(source, "id");
            String reference = draft.getReference();
            if (!one(db, "SELECT id FROM transactions WHERE reference_code=? AND from_account_id=?", reference, sender).isEmpty()) {
                return null;
            }
            Map<String, Object> beneficiary = one(db, BENEFICIARIES + " AND b.id=?", userId, draft.getBeneficiaryId());
            if (beneficiary.isEmpty()) {
                throw new IllegalArgumentException("The beneficiary was removed. Start a new transfer.");
            }
            long recipient = id(beneficiary, "account_id");
            BigDecimal amount = draft.getAmount();
            BigDecimal sourceBalance = (BigDecimal) source.get("balance");
            BigDecimal targetBalance = (BigDecimal) one(db, "SELECT balance FROM accounts WHERE id=?", recipient).get("balance");
            String rejection = null;
            if (!"ACTIVE".equals(beneficiary.get("status"))) {
                rejection = "Recipient wallet is blocked";
            } else if (sourceBalance.compareTo(amount) < 0) {
                rejection = "Insufficient balance";
            } else if (targetBalance.add(amount).compareTo(MAX_BALANCE) > 0) {
                rejection = "Recipient balance limit exceeded";
            }
            if (rejection != null) {
                record(db, sender, recipient, amount, "TRANSFER", "FAILED", reference, rejection);
            } else {
                update(db, "UPDATE accounts SET balance=balance-? WHERE id=?", amount, sender);
                update(db, "UPDATE accounts SET balance=balance+? WHERE id=?", amount, recipient);
                record(db, sender, recipient, amount, "TRANSFER", "COMPLETED", reference, "Wallet transfer");
            }
            return null;
        });
    }

    public List<Map<String, Object>> history(long accountId, boolean admin, int limit, int offset) throws SQLException {
        String order = "ORDER BY t.id DESC LIMIT ? OFFSET ?";
        if (admin) {
            return read(HISTORY + order, limit, offset);
        }
        return read(HISTORY + "WHERE t.from_account_id=? OR (t.to_account_id=? AND t.status='COMPLETED') " +
                order, accountId, accountId, limit, offset);
    }

    public Map<String, Object> receipt(long accountId, String reference) throws SQLException {
        return first(read(HISTORY + "WHERE t.from_account_id=? AND t.reference_code=?", accountId, reference));
    }

    public Map<String, Object> totals() throws SQLException {
        return first(read("SELECT (SELECT COUNT(*) FROM users WHERE role='CUSTOMER') AS customers, " +
                "(SELECT COUNT(*) FROM accounts) AS wallets, " +
                "(SELECT COUNT(*) FROM transactions WHERE kind='TRANSFER') AS transfers"));
    }

    public List<Map<String, Object>> customers(int limit, int offset) throws SQLException {
        return read("SELECT u.id,u.name,u.email,u.status,a.account_number,a.balance " +
                "FROM users u JOIN accounts a ON a.user_id=u.id ORDER BY u.id DESC LIMIT ? OFFSET ?", limit, offset);
    }
}
