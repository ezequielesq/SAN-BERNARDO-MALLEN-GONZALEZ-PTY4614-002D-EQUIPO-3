package com.smartrdp.backend.security;

import com.smartrdp.backend.config.JwtProperties;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;

@Component
@RequiredArgsConstructor
public class JwtTokenProvider {

    private static final String VERSION_SESION = "v";

    private final JwtProperties jwtProperties;

    private SecretKey getKey() {
        byte[] decoded = Base64.getDecoder().decode(jwtProperties.getSecret());
        return Keys.hmacShaKeyFor(decoded);
    }

    /** El sujeto del token es el id del usuario: el correo puede cambiar o pasar a otra persona, el id no. */
    public String generateToken(Long usuarioId, int versionSesion) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + jwtProperties.getExpirationMs());
        return Jwts.builder()
                .subject(String.valueOf(usuarioId))
                .claim(VERSION_SESION, versionSesion)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(getKey())
                .compact();
    }

    public boolean validateToken(String token) {
        try {
            Jwts.parser().verifyWith(getKey()).build().parseSignedClaims(token);
            getUsuarioId(token);
            getVersionSesion(token);
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }

    /** Un token cuyo sujeto no es un id (los anteriores llevaban el correo) no es válido: hay que iniciar sesión de nuevo. */
    public Long getUsuarioId(String token) {
        String sujeto = Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
        return Long.valueOf(sujeto);
    }

    /** Un token sin versión (anterior a la revocación de sesiones) no es válido. */
    public int getVersionSesion(String token) {
        Integer version = Jwts.parser()
                .verifyWith(getKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .get(VERSION_SESION, Integer.class);
        if (version == null) throw new JwtException("El token no trae versión de sesión.");
        return version;
    }
}
