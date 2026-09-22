package com.poolfund.user.service;

import com.poolfund.user.model.User;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwt;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Service
public class JwtService {
    @Value("${jwt.secret}")
    private String secretKey;

    @Value("${jwt.exp}")
    private long expInMillis;


    public String generateToken(User user){
       SecretKey key =  Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
       return Jwts.builder()
               .subject(String.valueOf(user.getId()))
               .claim("email",user.getEmail())
               .claim("role",user.getRole().name())
               .issuedAt(new Date())
               .expiration(new Date(System.currentTimeMillis() + expInMillis))
               .signWith(key)
               .compact();
    }


    public Claims parseAndValidateToken(String token){
        SecretKey key = Keys.hmacShaKeyFor(secretKey.getBytes(StandardCharsets.UTF_8));
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

    }
}
