package com.poolfund.user.service;

import com.poolfund.user.model.User;
import com.poolfund.user.support.TestUsers;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;


public class JwtServiceTest {
    private static final String SECRET ="unit-test-secret-unit-test-secret-0123456789";
    private static final long ONE_HOUR = 3_600_000L;

    private final JwtService jwtService = new JwtService(SECRET,ONE_HOUR);

    @Test
    void generatedToken_carriesIdentityClaimsAndExpiry(){
        User user = TestUsers.withId();

        Claims claims = jwtService.parseAndValidateToken(jwtService.generateToken(user));
        assertThat(claims.getSubject()).isEqualTo(user.getId().toString());
        assertThat(claims.get("email")).isEqualTo("ada@example.com");
        long lifetimeMs = claims.getExpiration().getTime() - claims.getIssuedAt().getTime();
        assertThat(lifetimeMs).isCloseTo(ONE_HOUR, within(1_000L));
    }

    @Test
    void expiredToken_isRejected(){
        JwtService alreadyExpired = new JwtService(SECRET, -1_000L);
        String token = alreadyExpired.generateToken(TestUsers.withId());

        assertThatThrownBy(()-> jwtService.parseAndValidateToken(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    void tokenSignedWithDifferentKey_isRejected(){
        JwtService attacker = new JwtService("attacker-secret-aattacker-secret-0123456789!", ONE_HOUR);
        String forged = attacker.generateToken(TestUsers.withId());

        assertThatThrownBy(()->jwtService.parseAndValidateToken(forged)).
                isInstanceOf(SignatureException.class);
    }

    @Test
    void tamperedpayload_isRejected(){
        String[] parts = jwtService.generateToken(TestUsers.withId()).split("\\.");
        String evilPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"%s\",\"role\":\"ADMIN\"}".formatted(UUID.randomUUID()).getBytes(StandardCharsets.UTF_8)
        );

        String tampered = parts[0] + "." + evilPayload + "." + parts[2];

        assertThatThrownBy(()->jwtService.parseAndValidateToken(tampered)).isInstanceOf(SignatureException.class);
    }

    @Test
    void malformedToken_isRejected(){
        assertThatThrownBy(()->jwtService.parseAndValidateToken("not-a-jwt")).isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void weakSecret_failAtConstruction_notAtFirstLogin(){
        assertThatThrownBy(()-> new JwtService("too-short",ONE_HOUR)).isInstanceOf(WeakKeyException.class);
    }
}
