package com.acvs.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.acvs.dto.ContactRequest;

/**
 * Sends contact form submissions via configured SMTP (Brevo) without exposing credentials.
 */
@Service
public class ContactService {

    private static final Logger log = LoggerFactory.getLogger(ContactService.class);

    private final JavaMailSender mailSender;
    private final String fromEmail;
    private final String toEmail;
    private final String mailUsername;
    private final String mailPassword;

    public ContactService(
            JavaMailSender mailSender,
            @Value("${app.contact.from-email:}") String fromEmail,
            @Value("${app.contact.to-email:}") String toEmail,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${spring.mail.password:}") String mailPassword
    ) {
        this.mailSender = mailSender;
        this.fromEmail = fromEmail;
        this.toEmail = toEmail;
        this.mailUsername = mailUsername;
        this.mailPassword = mailPassword;
    }

    public void sendContactMessage(ContactRequest request) {
        // Basic anti-spam honeypot check: silently ignore automated bot submissions.
        if (StringUtils.hasText(request.website())) {
            log.info("Ignored contact submission flagged by anti-spam honeypot.");
            return;
        }

        if (!StringUtils.hasText(fromEmail)
                || !StringUtils.hasText(toEmail)
                || !StringUtils.hasText(mailUsername)
                || !StringUtils.hasText(mailPassword)) {
            log.error("Contact email delivery is not configured. Missing required SMTP or recipient settings.");
            throw new IllegalStateException("Contact email service is currently unavailable.");
        }

        String sanitizedName = sanitizeHeaderValue(request.name());
        String sanitizedSubject = sanitizeHeaderValue(request.subject());

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(fromEmail.trim());
        message.setTo(toEmail.trim());
        message.setReplyTo(request.email().trim());
        message.setSubject("[ACVS Contact] " + sanitizedSubject);
        message.setText(
                "New contact form submission from ACVS:\n\n"
                        + "Name: " + sanitizedName + "\n"
                        + "Email: " + request.email().trim() + "\n"
                        + "Subject: " + sanitizedSubject + "\n\n"
                        + "Message:\n" + request.message().trim()
        );

        try {
            mailSender.send(message);
            log.info("Contact form email queued for delivery.");
        } catch (MailException ex) {
            log.error("Failed to send contact form email via SMTP: {}", ex.getClass().getSimpleName());
            throw new IllegalStateException("Unable to deliver your message right now. Please try again later.");
        }
    }

    private String sanitizeHeaderValue(String value) {
        return value.replaceAll("[\\r\\n]+", " ").trim();
    }
}
