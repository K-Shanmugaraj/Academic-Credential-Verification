package com.acvs.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.util.Base64;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.acvs.entity.CredentialClaim;
import com.fasterxml.jackson.databind.ObjectMapper;

class SdJwtAndCryptoUnitTest {

    @TempDir
    Path tempKeystoreDir;

    @Test
    void ed25519PrivateKeyIsEncryptedOutsideDatabaseAndSignsSdJwtSelectively() throws Exception {
        AesGcmEncryptionService aesService = new AesGcmEncryptionService(
                "unit-test-master-secret-at-least-32-bytes-long"
        );
        aesService.init();

        Ed25519KeyManager keyManager = new Ed25519KeyManager(aesService, tempKeystoreDir.toString());
        keyManager.init();

        KeyPair keyPair = keyManager.generateAndStoreKeyPair("inst-10-key01");
        Path storedKeyFile = tempKeystoreDir.resolve("inst-10-key01.key.enc");
        assertThat(Files.exists(storedKeyFile)).isTrue();

        // Stored key file is AES-256-GCM ciphertext, not raw PKCS#8 bytes
        String rawStored = Files.readString(storedKeyFile, StandardCharsets.UTF_8);
        assertThat(rawStored).isNotEqualTo(
                Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded())
        );

        PrivateKey loadedPrivateKey = keyManager.loadPrivateKey("inst-10-key01");
        PublicKey parsedPublicKey = keyManager.parsePublicKey(
                keyManager.encodePublicKey(keyPair.getPublic())
        );

        SdJwtService sdJwtService = new SdJwtService(new ObjectMapper(), keyManager);
        Map<CredentialClaim, String> claims = new EnumMap<>(CredentialClaim.class);
        claims.put(CredentialClaim.STUDENT_NAME, "Ananya Rao");
        claims.put(CredentialClaim.REGISTRATION_NUMBER, "21CS1042");
        claims.put(CredentialClaim.DEGREE, "B.Tech");
        claims.put(CredentialClaim.DEPARTMENT, "Computer Science");
        claims.put(CredentialClaim.GRADUATION_YEAR, "2026");
        claims.put(CredentialClaim.CGPA, "9.34");
        claims.put(CredentialClaim.ISSUE_DATE, "2026-05-15");

        SdJwtService.IssuedSdJwt issued = sdJwtService.issue(
                "ACVS-2026-TEST0001",
                10L,
                "National Institute of Technology",
                25L,
                "inst-10-key01",
                loadedPrivateKey,
                claims
        );

        // Build selective presentation disclosing ONLY DEGREE and GRADUATION_YEAR
        String selectivePresentation = sdJwtService.buildSelectivePresentation(
                issued.fullSdJwt(),
                Set.of(CredentialClaim.DEGREE, CredentialClaim.GRADUATION_YEAR)
        );

        // Undisclosed values (e.g. CGPA 9.34, registration number 21CS1042) must not appear in presentation
        String[] parts = selectivePresentation.split("~", -1);
        assertThat(parts).hasSize(4); // jwt + 2 disclosures + trailing empty
        assertThat(selectivePresentation).doesNotContain("9.34");
        assertThat(selectivePresentation).doesNotContain("21CS1042");

        SdJwtService.SdJwtVerificationResult verified = sdJwtService.verifyPresentation(
                selectivePresentation,
                parsedPublicKey,
                "inst-10-key01"
        );
        assertThat(verified.cryptographicallyValid()).isTrue();
        assertThat(verified.signatureValid()).isTrue();
        assertThat(verified.digestMatchValid()).isTrue();
        assertThat(verified.totalSignedDigestCount()).isEqualTo(7);
        assertThat(verified.disclosedClaims()).containsOnlyKeys(
                CredentialClaim.DEGREE,
                CredentialClaim.GRADUATION_YEAR
        );
        assertThat(verified.disclosedClaims().get(CredentialClaim.DEGREE)).isEqualTo("B.Tech");
        assertThat(verified.disclosedClaims().get(CredentialClaim.GRADUATION_YEAR)).isEqualTo("2026");

        // Tampering with a disclosed claim fails SHA-256 digest verification
        String forgedDisclosure = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "[\"fakesalt\",\"cgpa\",\"10.00\"]".getBytes(StandardCharsets.UTF_8)
        );
        String tamperedPresentation = parts[0] + "~" + forgedDisclosure + "~";
        SdJwtService.SdJwtVerificationResult tamperedResult = sdJwtService.verifyPresentation(
                tamperedPresentation,
                parsedPublicKey,
                "inst-10-key01"
        );
        assertThat(tamperedResult.cryptographicallyValid()).isFalse();
        assertThat(tamperedResult.signatureValid()).isTrue();
        assertThat(tamperedResult.digestMatchValid()).isFalse();
    }
}
