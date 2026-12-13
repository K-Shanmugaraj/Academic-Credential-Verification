package com.acvs.entity;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Strongly-typed credential claims eligible for SD-JWT selective disclosure.
 */
public enum CredentialClaim {
    STUDENT_NAME("studentName", "Student Name"),
    REGISTRATION_NUMBER("registrationNumber", "Registration Number"),
    DEGREE("degree", "Degree"),
    DEPARTMENT("department", "Department"),
    GRADUATION_YEAR("graduationYear", "Graduation Year"),
    CGPA("cgpa", "CGPA"),
    ISSUE_DATE("issueDate", "Issue Date");

    private static final Map<String, CredentialClaim> BY_KEY = Arrays.stream(values())
            .collect(Collectors.toUnmodifiableMap(CredentialClaim::getKey, Function.identity()));

    private final String key;
    private final String label;

    CredentialClaim(String key, String label) {
        this.key = key;
        this.label = label;
    }

    public String getKey() {
        return key;
    }

    public String getLabel() {
        return label;
    }

    public static CredentialClaim fromKey(String key) {
        return BY_KEY.get(key);
    }
}
