package com.acvs.crypto;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.acvs.entity.CredentialClaim;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Implements RFC 9901 style SD-JWT (Selective Disclosure JWT) using Ed25519 (EdDSA)
 * issuer signatures and salted SHA-256 claim digests.
 */
@Service
public class SdJwtService {

    private static final String SD_HASH_ALG = "sha-256";
    private static final Base64.Encoder B64_URL_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_URL_DEC = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final Ed25519KeyManager keyManager;
    private final SecureRandom secureRandom = new SecureRandom();

    public SdJwtService(ObjectMapper objectMapper, Ed25519KeyManager keyManager) {
        this.objectMapper = objectMapper;
        this.keyManager = keyManager;
    }

    public IssuedSdJwt issue(
            String credentialId,
            Long institutionId,
            String institutionName,
            Long studentId,
            String keyId,
            PrivateKey privateKey,
            Map<CredentialClaim, String> claims
    ) {
        try {
            Map<CredentialClaim, String> disclosuresByClaim = new EnumMap<>(CredentialClaim.class);
            List<String> digests = new ArrayList<>(claims.size());
            List<String> orderedDisclosures = new ArrayList<>(claims.size());

            for (CredentialClaim claim : CredentialClaim.values()) {
                String value = claims.get(claim);
                if (value == null) {
                    continue;
                }
                String salt = generateSalt();
                List<Object> disclosureArray = List.of(salt, claim.getKey(), value);
                String disclosureJson = objectMapper.writeValueAsString(disclosureArray);
                String encodedDisclosure = B64_URL_ENC.encodeToString(
                        disclosureJson.getBytes(StandardCharsets.UTF_8)
                );
                String digest = sha256Base64Url(encodedDisclosure);

                disclosuresByClaim.put(claim, encodedDisclosure);
                orderedDisclosures.add(encodedDisclosure);
                digests.add(digest);
            }

            // Shuffle digests so array position does not reveal omitted claim identities
            Collections.shuffle(digests, secureRandom);

            Map<String, Object> header = new LinkedHashMap<>();
            header.put("alg", "EdDSA");
            header.put("typ", "vc+sd-jwt");
            header.put("kid", keyId);

            long issuedAt = Instant.now().getEpochSecond();
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("iss", "acvs:institution:" + institutionId);
            payload.put("institutionName", institutionName);
            payload.put("sub", "acvs:student:" + studentId);
            payload.put("jti", credentialId);
            payload.put("iat", issuedAt);
            payload.put("_sd_alg", SD_HASH_ALG);
            payload.put("_sd", digests);

            String encodedHeader = B64_URL_ENC.encodeToString(objectMapper.writeValueAsBytes(header));
            String encodedPayload = B64_URL_ENC.encodeToString(objectMapper.writeValueAsBytes(payload));
            String signingInput = encodedHeader + "." + encodedPayload;

            byte[] signatureBytes = keyManager.sign(
                    signingInput.getBytes(StandardCharsets.US_ASCII),
                    privateKey
            );
            String encodedSignature = B64_URL_ENC.encodeToString(signatureBytes);
            String issuerSignedJwt = signingInput + "." + encodedSignature;

            StringBuilder fullSdJwt = new StringBuilder(issuerSignedJwt);
            for (String disclosure : orderedDisclosures) {
                fullSdJwt.append('~').append(disclosure);
            }
            fullSdJwt.append('~');

            String payloadSha256Hex = sha256Hex(issuerSignedJwt);

            return new IssuedSdJwt(
                    issuerSignedJwt,
                    fullSdJwt.toString(),
                    disclosuresByClaim,
                    payloadSha256Hex,
                    encodedSignature
            );
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to issue SD-JWT credential", ex);
        }
    }

    public String buildSelectivePresentation(String fullSdJwt, Set<CredentialClaim> approvedClaims) {
        if (fullSdJwt == null || fullSdJwt.isBlank()) {
            throw new IllegalArgumentException("SD-JWT credential is empty");
        }
        String[] segments = fullSdJwt.split("~", -1);
        if (segments.length < 2) {
            throw new IllegalArgumentException("Malformed SD-JWT credential format");
        }

        String issuerSignedJwt = segments[0];
        StringBuilder presentation = new StringBuilder(issuerSignedJwt);

        for (int i = 1; i < segments.length; i++) {
            String disclosure = segments[i];
            if (disclosure == null || disclosure.isBlank()) {
                continue;
            }
            DecodedDisclosure decoded = decodeDisclosure(disclosure);
            CredentialClaim claim = CredentialClaim.fromKey(decoded.claimName());
            if (claim != null && approvedClaims.contains(claim)) {
                presentation.append('~').append(disclosure);
            }
        }
        presentation.append('~');
        return presentation.toString();
    }

    public SdJwtVerificationResult verifyPresentation(
            String sdJwtPresentation,
            PublicKey issuerPublicKey,
            String expectedKeyId
    ) {
        try {
            if (sdJwtPresentation == null || sdJwtPresentation.isBlank()) {
                return SdJwtVerificationResult.failure("SD-JWT presentation is empty");
            }

            String[] segments = sdJwtPresentation.split("~", -1);
            String issuerSignedJwt = segments[0];
            String[] jwtParts = issuerSignedJwt.split("\\.");
            if (jwtParts.length != 3) {
                return SdJwtVerificationResult.failure("Malformed JWS structure");
            }

            Map<String, Object> header = objectMapper.readValue(
                    B64_URL_DEC.decode(jwtParts[0]),
                    new TypeReference<>() {}
            );
            String alg = asString(header.get("alg"));
            String kid = asString(header.get("kid"));
            if (!"EdDSA".equals(alg)) {
                return SdJwtVerificationResult.failure("Unsupported JWS signing algorithm: " + alg);
            }
            if (expectedKeyId != null && !expectedKeyId.equals(kid)) {
                return SdJwtVerificationResult.failure("Signing key ID mismatch");
            }

            String signingInput = jwtParts[0] + "." + jwtParts[1];
            byte[] signatureBytes = B64_URL_DEC.decode(jwtParts[2]);
            boolean signatureValid = keyManager.verify(
                    signingInput.getBytes(StandardCharsets.US_ASCII),
                    signatureBytes,
                    issuerPublicKey
            );
            if (!signatureValid) {
                return new SdJwtVerificationResult(
                        false,
                        false,
                        false,
                        null,
                        null,
                        null,
                        kid,
                        0L,
                        Map.of(),
                        0,
                        "Ed25519 issuer signature verification failed"
                );
            }

            Map<String, Object> payload = objectMapper.readValue(
                    B64_URL_DEC.decode(jwtParts[1]),
                    new TypeReference<>() {}
            );
            String sdAlg = asString(payload.get("_sd_alg"));
            if (!SD_HASH_ALG.equalsIgnoreCase(sdAlg)) {
                return SdJwtVerificationResult.failure("Unsupported _sd_alg: " + sdAlg);
            }

            Object rawDigests = payload.get("_sd");
            if (!(rawDigests instanceof List<?> digestList)) {
                return SdJwtVerificationResult.failure("Missing _sd digest array in JWT payload");
            }
            Set<String> signedDigests = new HashSet<>();
            for (Object item : digestList) {
                if (item instanceof String digestStr) {
                    signedDigests.add(digestStr);
                }
            }

            Map<CredentialClaim, String> disclosedClaims = new EnumMap<>(CredentialClaim.class);
            Set<String> seenDigests = new HashSet<>();

            for (int i = 1; i < segments.length; i++) {
                String disclosure = segments[i];
                if (disclosure == null || disclosure.isBlank()) {
                    continue;
                }
                String digest = sha256Base64Url(disclosure);
                if (!signedDigests.contains(digest)) {
                    return new SdJwtVerificationResult(
                            true,
                            false,
                            false,
                            asString(payload.get("jti")),
                            asString(payload.get("iss")),
                            asString(payload.get("institutionName")),
                            kid,
                            asLong(payload.get("iat")),
                            Map.of(),
                            signedDigests.size(),
                            "Disclosed claim SHA-256 digest does not match any issuer-signed _sd digest"
                    );
                }
                if (!seenDigests.add(digest)) {
                    return SdJwtVerificationResult.failure("Duplicate selective disclosure detected");
                }

                DecodedDisclosure decoded = decodeDisclosure(disclosure);
                CredentialClaim claim = CredentialClaim.fromKey(decoded.claimName());
                if (claim == null) {
                    return SdJwtVerificationResult.failure("Unknown disclosed claim: " + decoded.claimName());
                }
                disclosedClaims.put(claim, decoded.claimValue());
            }

            return new SdJwtVerificationResult(
                    true,
                    true,
                    true,
                    asString(payload.get("jti")),
                    asString(payload.get("iss")),
                    asString(payload.get("institutionName")),
                    kid,
                    asLong(payload.get("iat")),
                    Collections.unmodifiableMap(disclosedClaims),
                    signedDigests.size(),
                    null
            );
        } catch (Exception ex) {
            return SdJwtVerificationResult.failure("Failed to verify SD-JWT presentation: " + ex.getMessage());
        }
    }

    public String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private String sha256Base64Url(String asciiInput) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(asciiInput.getBytes(StandardCharsets.US_ASCII));
            return B64_URL_ENC.encodeToString(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }

    private String generateSalt() {
        byte[] bytes = new byte[16];
        secureRandom.nextBytes(bytes);
        return B64_URL_ENC.encodeToString(bytes);
    }

    private DecodedDisclosure decodeDisclosure(String encodedDisclosure) {
        try {
            byte[] decodedBytes = B64_URL_DEC.decode(encodedDisclosure);
            List<Object> parts = objectMapper.readValue(decodedBytes, new TypeReference<>() {});
            if (parts.size() != 3) {
                throw new IllegalArgumentException("SD-JWT disclosure must contain 3 elements");
            }
            String salt = String.valueOf(parts.get(0));
            String name = String.valueOf(parts.get(1));
            String value = String.valueOf(parts.get(2));
            if (salt.isBlank() || name.isBlank()) {
                throw new IllegalArgumentException("SD-JWT disclosure salt/name cannot be blank");
            }
            return new DecodedDisclosure(salt, name, value);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Invalid SD-JWT disclosure encoding", ex);
        }
    }

    private String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        return 0L;
    }

    private record DecodedDisclosure(String salt, String claimName, String claimValue) {
    }

    public record IssuedSdJwt(
            String issuerSignedJwt,
            String fullSdJwt,
            Map<CredentialClaim, String> disclosuresByClaim,
            String payloadSha256Hex,
            String issuerSignatureBase64Url
    ) {
    }

    public record SdJwtVerificationResult(
            boolean signatureValid,
            boolean digestMatchValid,
            boolean cryptographicallyValid,
            String credentialId,
            String issuer,
            String institutionName,
            String keyId,
            long issuedAtEpochSeconds,
            Map<CredentialClaim, String> disclosedClaims,
            int totalSignedDigestCount,
            String errorMessage
    ) {
        public static SdJwtVerificationResult failure(String errorMessage) {
            return new SdJwtVerificationResult(
                    false,
                    false,
                    false,
                    null,
                    null,
                    null,
                    null,
                    0L,
                    Map.of(),
                    0,
                    errorMessage
            );
        }
    }
}
