package com.acvs.crypto;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;

/**
 * Generates Ed25519 signing keys and persists encrypted private keys outside MySQL.
 */
@Service
public class Ed25519KeyManager {

    private static final String ALGORITHM = "Ed25519";
    private static final Pattern SAFE_KEY_ID = Pattern.compile("^[a-zA-Z0-9_-]{4,80}$");

    private final AesGcmEncryptionService encryptionService;
    private final Path keystoreDirectory;

    public Ed25519KeyManager(
            AesGcmEncryptionService encryptionService,
            @Value("${app.keystore.directory:./keystore/institutions}") String keystoreDirectory
    ) {
        this.encryptionService = encryptionService;
        this.keystoreDirectory = Path.of(keystoreDirectory).toAbsolutePath().normalize();
    }

    @PostConstruct
    public void init() {
        try {
            Files.createDirectories(keystoreDirectory);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to initialize external keystore directory", ex);
        }
    }

    public KeyPair generateAndStoreKeyPair(String keyId) {
        validateKeyId(keyId);
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance(ALGORITHM);
            KeyPair keyPair = generator.generateKeyPair();

            String encryptedPrivateKey = encryptionService.encryptBytes(keyPair.getPrivate().getEncoded());
            Path keyFile = resolveKeyPath(keyId);
            Files.createDirectories(keyFile.getParent());
            Files.writeString(keyFile, encryptedPrivateKey, StandardCharsets.UTF_8);

            return keyPair;
        } catch (GeneralSecurityException | IOException ex) {
            throw new IllegalStateException("Failed to generate and store Ed25519 signing key", ex);
        }
    }

    public PrivateKey loadPrivateKey(String keyId) {
        validateKeyId(keyId);
        try {
            Path keyFile = resolveKeyPath(keyId);
            if (!Files.exists(keyFile)) {
                throw new IllegalStateException("Encrypted private signing key not found for keyId: " + keyId);
            }
            String encryptedPrivateKey = Files.readString(keyFile, StandardCharsets.UTF_8).trim();
            byte[] pkcs8Bytes = encryptionService.decryptBytes(encryptedPrivateKey);
            KeyFactory keyFactory = KeyFactory.getInstance(ALGORITHM);
            return keyFactory.generatePrivate(new PKCS8EncodedKeySpec(pkcs8Bytes));
        } catch (GeneralSecurityException | IOException ex) {
            throw new IllegalStateException("Failed to load Ed25519 private signing key", ex);
        }
    }

    public PublicKey parsePublicKey(String base64PublicKey) {
        try {
            byte[] x509Bytes = Base64.getDecoder().decode(base64PublicKey);
            KeyFactory keyFactory = KeyFactory.getInstance(ALGORITHM);
            return keyFactory.generatePublic(new X509EncodedKeySpec(x509Bytes));
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to parse Ed25519 public key", ex);
        }
    }

    public String encodePublicKey(PublicKey publicKey) {
        return Base64.getEncoder().encodeToString(publicKey.getEncoded());
    }

    public byte[] sign(byte[] payload, PrivateKey privateKey) {
        try {
            Signature signature = Signature.getInstance(ALGORITHM);
            signature.initSign(privateKey);
            signature.update(payload);
            return signature.sign();
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Ed25519 signing failed", ex);
        }
    }

    public boolean verify(byte[] payload, byte[] signatureBytes, PublicKey publicKey) {
        try {
            Signature signature = Signature.getInstance(ALGORITHM);
            signature.initVerify(publicKey);
            signature.update(payload);
            return signature.verify(signatureBytes);
        } catch (GeneralSecurityException ex) {
            return false;
        }
    }

    private void validateKeyId(String keyId) {
        if (keyId == null || !SAFE_KEY_ID.matcher(keyId).matches()) {
            throw new IllegalArgumentException("Invalid signing key identifier");
        }
    }

    private Path resolveKeyPath(String keyId) {
        Path resolved = keystoreDirectory.resolve(keyId + ".key.enc").normalize();
        if (!resolved.startsWith(keystoreDirectory)) {
            throw new IllegalArgumentException("Invalid keystore path");
        }
        return resolved;
    }
}
