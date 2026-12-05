package com.ottawa311.db;

import java.sql.*;
import java.time.Instant;
import java.util.Locale;


/**
 * User Data - managing resident authentication and registration.
 * PR0001: Resident registration, user login authentication
 */

public class UserDAO {

    public static class Account {
        public final String email, role, department;
        public final boolean emailVerified;

        public Account(String email, String role, String department, boolean emailVerified) {
            this.email = email;
            this.role = role;
            this.department = department;
            this.emailVerified = emailVerified;
        }
    }

    public Account findByEmail(String email) {
        if (email == null) {
            return null;
        }
        String sql = "SELECT email, role, department, email_verified FROM users WHERE LOWER(email) = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.toLowerCase(Locale.ROOT));
            try (ResultSet rs = stmt.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                return new Account(
                    rs.getString("email"),
                    rs.getString("role"),
                    rs.getString("department"),
                    rs.getBoolean("email_verified")
                );
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to look up user: " + email, e);
        }
    }

    public String findPasswordHashByEmail(String email) {
        if (email == null) {
            return null;
        }
        String sql = "SELECT password_hash FROM users WHERE LOWER(email) = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.toLowerCase(Locale.ROOT));
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("password_hash") : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to read password hash for: " + email, e);
        }
    }

    public boolean insertResident(String email, String passwordHash, String verificationToken) {
        String checkSql = "SELECT COUNT(*) FROM users WHERE LOWER(email) = ?";
        String insertSql = "INSERT INTO users (email, password_hash, role, department, email_verified, verification_token) "
                + "VALUES (?, ?, 'RESIDENT', '', FALSE, ?)";
        String normalized = email.toLowerCase(Locale.ROOT);

        try (Connection conn = DBConnection.getInstance().getConnection()) {
            try (PreparedStatement check = conn.prepareStatement(checkSql)) {
                check.setString(1, normalized);
                try (ResultSet rs = check.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        return false;
                    }
                }
            }
            try (PreparedStatement insert = conn.prepareStatement(insertSql)) {
                insert.setString(1, normalized);
                insert.setString(2, passwordHash);
                insert.setString(3, verificationToken);
                return insert.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to register resident: " + email, e);
        }
    }

    public boolean consumeVerificationToken(String token) {
        if (token == null || token.trim().isEmpty()) {
            return false;
        }
        String sql = "UPDATE users SET email_verified = TRUE, verification_token = NULL "
                + "WHERE verification_token = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, token.trim());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to verify email token", e);
        }
    }

    public boolean saveResetToken(String email, String token, Instant expiresAt) {
        if (email == null || token == null || expiresAt == null) {
            return false;
        }
        String sql = "UPDATE users SET reset_token = ?, reset_expires_at = ? WHERE LOWER(email) = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, token);
            stmt.setTimestamp(2, Timestamp.from(expiresAt));
            stmt.setString(3, email.toLowerCase(Locale.ROOT));
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to save reset token for: " + email, e);
        }
    }

    public boolean updatePasswordByValidToken(String token, String newPasswordHash) {
        if (token == null || token.trim().isEmpty() || newPasswordHash == null) {
            return false;
        }
        String selectSql = "SELECT reset_expires_at FROM users WHERE reset_token = ?";
        String updateSql = "UPDATE users SET password_hash = ?, reset_token = NULL, reset_expires_at = NULL "
                + "WHERE reset_token = ?";
        String trimmedToken = token.trim();

        try (Connection conn = DBConnection.getInstance().getConnection()) {
            try (PreparedStatement select = conn.prepareStatement(selectSql)) {
                select.setString(1, trimmedToken);
                try (ResultSet rs = select.executeQuery()) {
                    if (!rs.next()) {
                        return false;
                    }
                    Timestamp expires = rs.getTimestamp("reset_expires_at");
                    if (expires == null || expires.toInstant().isBefore(Instant.now())) {
                        return false;
                    }
                }
            }
            try (PreparedStatement update = conn.prepareStatement(updateSql)) {
                update.setString(1, newPasswordHash);
                update.setString(2, trimmedToken);
                return update.executeUpdate() > 0;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to reset password with token", e);
        }
    }
    
    public String findVerificationTokenByEmail(String email) {
        if (email == null) {
            return null;
        }
        String sql = "SELECT verification_token FROM users WHERE LOWER(email) = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.toLowerCase(Locale.ROOT));
            try (ResultSet rs = stmt.executeQuery()) {
                return rs.next() ? rs.getString("verification_token") : null;
            }
        } catch (SQLException e) {
            throw new DataAccessException("Failed to fetch verification token for: " + email, e);
        }
    }

    public void setVerificationToken(String email, String token) {
        if (email == null || token == null) {
            return;
        }
        String sql = "UPDATE users SET verification_token = ? WHERE LOWER(email) = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, token);
            stmt.setString(2, email.toLowerCase(Locale.ROOT));
            stmt.executeUpdate();
        } catch (SQLException e) {
            throw new DataAccessException("Failed to store verification token for: " + email, e);
        }
    }

    public boolean verifyEmailForUser(String email, String token) {
        if (email == null || token == null || token.trim().isEmpty()) {
            return false;
        }
        String sql = "UPDATE users SET email_verified = TRUE, verification_token = NULL "
                + "WHERE LOWER(email) = ? AND verification_token = ?";
        try (Connection conn = DBConnection.getInstance().getConnection();
             PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, email.toLowerCase(Locale.ROOT));
            stmt.setString(2, token.trim());
            return stmt.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DataAccessException("Failed to verify email during login for: " + email, e);
        }
    }
}