package com.campusconnect.config;

import com.campusconnect.domain.Role;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;
import java.util.Locale;

/**
 * Authorized admin college emails, configured via the ADMIN_COLLEGE_EMAILS environment variable
 * (comma-separated). Admin status is never stored in the database, so the existing {@code students}
 * table needs no {@code role} column.
 */
@ConfigurationProperties(prefix = "campusconnect.admin")
public record AdminProperties(List<String> collegeEmails) {

    public AdminProperties {
        collegeEmails = collegeEmails == null ? List.of() : collegeEmails.stream()
                .filter(email -> email != null && !email.isBlank())
                .map(email -> email.trim().toLowerCase(Locale.ROOT))
                .toList();
    }

    public boolean isAdmin(String collegeEmail) {
        if (collegeEmail == null || collegeEmails.isEmpty()) {
            return false;
        }
        return collegeEmails.contains(collegeEmail.trim().toLowerCase(Locale.ROOT));
    }

    public Role roleFor(String collegeEmail) {
        return isAdmin(collegeEmail) ? Role.ADMIN : Role.STUDENT;
    }
}
