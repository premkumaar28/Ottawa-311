package com.ottawa311.service;

import com.ottawa311.db.PasswordHasher;
import com.ottawa311.db.UserDAO;
import com.ottawa311.db.UserDAO.Account;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Logger;

/**
 * Business logic service for user authentication, resident registration,
 * email verification, and password recovery.
 */
public class AccountService {

	private static final Logger LOG = Logger.getLogger(AccountService.class.getName());
    private static final long RESET_TTL_MINUTES = 30;

    public enum LoginStatus {
        SUCCESS,
        INVALID_CREDENTIALS,
        UNVERIFIED_EMAIL
    }

    public static class LoginResult {
        public final LoginStatus status;
        public final Account account;

        private LoginResult(LoginStatus status, Account account) {
            this.status = status;
            this.account = account;
        }

        public static LoginResult success(Account account) {
            return new LoginResult(LoginStatus.SUCCESS, account);
        }

        public static LoginResult invalid() {
            return new LoginResult(LoginStatus.INVALID_CREDENTIALS, null);
        }

        public static LoginResult unverified() {
            return new LoginResult(LoginStatus.UNVERIFIED_EMAIL, null);
        }
    }

    private final UserDAO userDAO;

    public AccountService() {
        this(new UserDAO());
    }

    public AccountService(UserDAO userDAO) {
        this.userDAO = userDAO;
    }

    /**
     * Authenticates credentials. If the account is not yet verified and a matching
     * verification token is supplied during login, verifies the email and signs in.
     */
    public LoginResult login(String email, String plainPassword, String verificationToken, String baseAuthUrl) {
        if (email == null || plainPassword == null) {
            return LoginResult.invalid();
        }
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        String storedHash = userDAO.findPasswordHashByEmail(normalized);
        if (!PasswordHasher.verify(plainPassword, storedHash)) {
            return LoginResult.invalid();
        }

        Account account = userDAO.findByEmail(normalized);
        if (account == null) {
            return LoginResult.invalid();
        }

        if (!account.emailVerified) {
            if (verificationToken != null && !verificationToken.trim().isEmpty()) {
                boolean verified = userDAO.verifyEmailForUser(normalized, verificationToken.trim());
                if (verified) {
                    account = userDAO.findByEmail(normalized);
                    return LoginResult.success(account);
                }
            }
            String token = userDAO.findVerificationTokenByEmail(normalized);
            if (token == null || token.isEmpty()) {
                token = UUID.randomUUID().toString();
                userDAO.setVerificationToken(normalized, token);
            }
            String verifyLink = baseAuthUrl + "?verifyToken=" + token;
            LOG.info("[EMAIL VERIFICATION] To: " + normalized + " | Token: " + token + " | Link: " + verifyLink);
            return LoginResult.unverified();
        }

        return LoginResult.success(account);
    }

    //Registers a new resident with a salted hash and logs a simulated verification token/URL.
    public boolean registerResident(String email, String plainPassword, String baseAuthUrl) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        String token = UUID.randomUUID().toString();
        String hashed = PasswordHasher.hash(plainPassword);

        if (!userDAO.insertResident(normalized, hashed, token)) {
            return false;
        }
        String verifyLink = baseAuthUrl + "?verifyToken=" + token;
        LOG.info("[EMAIL VERIFICATION] To: " + normalized + " | Token: " + token + " | Link: " + verifyLink);
        return true;
    }

    public boolean verifyEmailToken(String token) {
        return userDAO.consumeVerificationToken(token);
    }

    //Generates a reset token and logs a simulated recovery link/token if the email exists.
    public void initiatePasswordRecovery(String email, String baseResetUrl) {
        String normalized = email.trim().toLowerCase(Locale.ROOT);
        if (userDAO.findByEmail(normalized) == null) {
            return;
        }
        String token = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plus(RESET_TTL_MINUTES, ChronoUnit.MINUTES);
        if (userDAO.saveResetToken(normalized, token, expiresAt)) {
            String resetLink = baseResetUrl + "?resetToken=" + token;
            LOG.info("[PASSWORD RECOVERY] To: " + normalized
                    + " | Token: " + token
                    + " | Link: " + resetLink
                    + " | Expires: " + expiresAt);
        }
    }

    public boolean resetPassword(String token, String newPlainPassword) {
        String newHash = PasswordHasher.hash(newPlainPassword);
        return userDAO.updatePasswordByValidToken(token, newHash);
    }
}