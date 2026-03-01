package com.systemdesigndaily.service;

import com.eatthepath.otp.TimeBasedOneTimePasswordGenerator;
import com.systemdesigndaily.config.JwtTokenProvider;
import com.systemdesigndaily.dto.AuthResponse;
import com.systemdesigndaily.dto.TwoFactorSetupResponse;
import com.systemdesigndaily.dto.TwoFactorStatusResponse;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.repository.UserRepository;
import org.apache.commons.codec.binary.Base32;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.Key;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final String TOTP_ISSUER = "System Design Daily";
    private static final int TOTP_SECRET_BYTES = 20;

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final AuthenticationManager authenticationManager;
    private final TimeBasedOneTimePasswordGenerator totpGenerator;

    @Value("${app.issuer-name:" + TOTP_ISSUER + "}")
    private String totpIssuer;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtTokenProvider jwtTokenProvider,
                       AuthenticationManager authenticationManager) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenProvider = jwtTokenProvider;
        this.authenticationManager = authenticationManager;
        this.totpGenerator = new TimeBasedOneTimePasswordGenerator(Duration.ofSeconds(30), 6);
    }

    @Transactional
    public AuthResponse register(String email, String password) {
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Email already registered: " + email);
        }

        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(password))
                .build();
        user = userRepository.save(user);

        String token = jwtTokenProvider.generateToken(email);
        log.info("User registered: {}", email);
        return new AuthResponse(token, user.getId(), user.getEmail());
    }

    public AuthResponse login(String email, String password, String totpCode) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, password)
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));

        if (user.isTotpEnabled()) {
            if (totpCode == null || totpCode.isBlank()) {
                String tempToken = jwtTokenProvider.generateTotpPendingToken(email);
                log.info("Login requires TOTP for: {}", email);
                return new AuthResponse(tempToken, user.getId(), user.getEmail(), true);
            }
            if (!verifyTotpCode(user.getTotpSecret(), totpCode)) {
                throw new IllegalArgumentException("Invalid verification code");
            }
        }

        String token = jwtTokenProvider.generateToken(email);
        log.info("User logged in: {}", email);
        return new AuthResponse(token, user.getId(), user.getEmail());
    }

    public AuthResponse verifyTotpForLogin(String tempToken, String code) {
        if (!jwtTokenProvider.validateToken(tempToken) || !jwtTokenProvider.isTotpPendingToken(tempToken)) {
            throw new IllegalArgumentException("Invalid or expired login session. Please sign in again.");
        }
        String email = jwtTokenProvider.getEmailFromToken(tempToken);
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (!user.isTotpEnabled()) {
            throw new IllegalArgumentException("2FA not enabled for this account");
        }
        if (!verifyTotpCode(user.getTotpSecret(), code)) {
            throw new IllegalArgumentException("Invalid verification code");
        }
        String token = jwtTokenProvider.generateToken(email);
        log.info("User logged in with TOTP: {}", email);
        return new AuthResponse(token, user.getId(), user.getEmail());
    }

    public TwoFactorSetupResponse setup2fa(UserDetails principal) {
        User user = getCurrentUser(principal);
        if (user.isTotpEnabled()) {
            throw new IllegalStateException("2FA is already enabled");
        }
        String secret = generateTotpSecret();
        user.setTotpSecret(secret);
        user.setTotpEnabled(false);
        userRepository.save(user);
        String qrCodeUrl = buildOtpauthUrl(user.getEmail(), secret);
        log.info("2FA setup started for: {}", user.getEmail());
        return new TwoFactorSetupResponse(secret, qrCodeUrl);
    }

    @Transactional
    public void verify2faSetup(UserDetails principal, String code) {
        User user = getCurrentUser(principal);
        if (user.getTotpSecret() == null) {
            throw new IllegalStateException("2FA setup not started. Call setup first.");
        }
        if (!verifyTotpCode(user.getTotpSecret(), code)) {
            throw new IllegalArgumentException("Invalid verification code");
        }
        user.setTotpEnabled(true);
        userRepository.save(user);
        log.info("2FA enabled for: {}", user.getEmail());
    }

    @Transactional
    public void disable2fa(UserDetails principal) {
        User user = getCurrentUser(principal);
        user.setTotpSecret(null);
        user.setTotpEnabled(false);
        userRepository.save(user);
        log.info("2FA disabled for: {}", user.getEmail());
    }

    public TwoFactorStatusResponse get2faStatus(UserDetails principal) {
        User user = getCurrentUser(principal);
        return new TwoFactorStatusResponse(user.isTotpEnabled());
    }

    public User getCurrentUser(UserDetails principal) {
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
    }

    private String generateTotpSecret() {
        SecureRandom random = new SecureRandom();
        byte[] bytes = new byte[TOTP_SECRET_BYTES];
        random.nextBytes(bytes);
        return new Base32().encodeToString(bytes).replace("=", "");
    }

    private String buildOtpauthUrl(String email, String secret) {
        try {
            String label = URLEncoder.encode(totpIssuer + ":" + email, StandardCharsets.UTF_8);
            String issuerEnc = URLEncoder.encode(totpIssuer, StandardCharsets.UTF_8);
            return "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + issuerEnc + "&algorithm=SHA1&digits=6&period=30";
        } catch (Exception e) {
            throw new RuntimeException("Failed to build TOTP URL", e);
        }
    }

    private boolean verifyTotpCode(String secretBase32, String userCode) {
        if (secretBase32 == null || userCode == null || userCode.length() != 6) {
            return false;
        }
        try {
            Base32 base32 = new Base32();
            byte[] decoded = base32.decode(secretBase32.toUpperCase());
            Key key = new SecretKeySpec(decoded, totpGenerator.getAlgorithm());
            Instant now = Instant.now();
            for (int i = -1; i <= 1; i++) {
                Instant instant = now.plus(Duration.ofSeconds(30L * i));
                String expected = totpGenerator.generateOneTimePasswordString(key, instant);
                if (userCode.trim().equals(expected)) {
                    return true;
                }
            }
            return false;
        } catch (InvalidKeyException e) {
            log.warn("TOTP verification failed for key", e);
            return false;
        }
    }
}
