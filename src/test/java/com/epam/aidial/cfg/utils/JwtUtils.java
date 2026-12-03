package com.epam.aidial.cfg.utils;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;

import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

public class JwtUtils {

    public static final String SECRET_KEY = "test_secret_key_for_token_signature";
    public static final String HMAC_SHA256 = "HmacSHA256";

    public static String generateTestToken(final String audience,
                                           final String issuer,
                                           final Map<String, Object> claims) {
        final var nowMillis = System.currentTimeMillis();
        final var now = new Date(nowMillis);
        final var exp = new Date(nowMillis + 900000);

        final var claimsBuilder = new JWTClaimsSet.Builder()
                .audience(audience)
                .issuer(issuer);
        claims.forEach(claimsBuilder::claim);
        final var claimsSet = claimsBuilder
                .issueTime(now)
                .expirationTime(exp)
                .build();

        try {
            final var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claimsSet);
            jwt.sign(new MACSigner(SECRET_KEY.getBytes(StandardCharsets.UTF_8)));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Failed to sign test JWT", e);
        }
    }
}
