package com.stadiumrush.lab;

import jakarta.servlet.http.Cookie;

import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;
import javax.net.ssl.X509TrustManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.X509Certificate;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HexFormat;
import java.util.Random;

// VULNÉRABLE EXPRÈS (TP SonarQube) : mauvaises pratiques de sécurité. Ne jamais déployer.
public class BadPractices {

    // Mot de passe écrit dans le code (valeur fictive)
    public Connection connect() throws SQLException {
        return DriverManager.getConnection("jdbc:h2:mem:lab", "sa", "faux-mot-de-passe");
    }

    // MD5 n'est pas adapté aux mots de passe
    public String hashPassword(String password) throws Exception {
        byte[] hash = MessageDigest.getInstance("MD5").digest(password.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(hash);
    }

    // Le mode ECB laisse voir les blocs identiques
    public byte[] encrypt(byte[] key, byte[] data) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"));
        return cipher.doFinal(data);
    }

    // Random est prévisible : interdit pour un jeton de session
    public String sessionToken() {
        return Long.toHexString(new Random().nextLong());
    }

    // Cookie de session sans HttpOnly ni Secure
    public Cookie sessionCookie(String token) {
        Cookie cookie = new Cookie("SESSION", token);
        cookie.setHttpOnly(false);
        cookie.setSecure(false);
        return cookie;
    }

    // Accepte tous les certificats TLS
    public X509TrustManager trustEverything() {
        return new X509TrustManager() {
            @Override
            public void checkClientTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public void checkServerTrusted(X509Certificate[] chain, String authType) {
            }

            @Override
            public X509Certificate[] getAcceptedIssuers() {
                return new X509Certificate[0];
            }
        };
    }
}
