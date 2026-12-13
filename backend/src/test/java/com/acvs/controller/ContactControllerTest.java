package com.acvs.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.contact.from-email=shanmugarajk2205@gmail.com",
        "app.contact.to-email=receiver@example.com",
        "spring.mail.username=test-smtp-user",
        "spring.mail.password=test-smtp-key"
})
class ContactControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private JavaMailSender mailSender;

    @Test
    void submitContactForm_validRequest_returnsOkAndSendsEmail() throws Exception {
        doNothing().when(mailSender).send(any(SimpleMailMessage.class));

        String payload = """
                {
                  "name": "Jane Doe",
                  "email": "jane@example.com",
                  "subject": "Institutional Onboarding",
                  "message": "We would like to onboard our university to ACVS.",
                  "website": ""
                }
                """;

        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Your message has been sent successfully."));

        verify(mailSender).send(any(SimpleMailMessage.class));
    }

    @Test
    void submitContactForm_invalidInput_returnsBadRequest() throws Exception {
        String payload = """
                {
                  "name": "",
                  "email": "not-an-email",
                  "subject": "Hi",
                  "message": "short"
                }
                """;

        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isBadRequest());

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void submitContactForm_honeypotFilled_ignoresSilentlyWithoutSendingEmail() throws Exception {
        String payload = """
                {
                  "name": "Bot User",
                  "email": "bot@example.com",
                  "subject": "Spam Subject",
                  "message": "This is an automated spam message.",
                  "website": "https://spam.example.com"
                }
                """;

        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        verify(mailSender, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void submitContactForm_smtpFailure_returnsServiceUnavailableWithoutExposingSecrets() throws Exception {
        doThrow(new MailSendException("SMTP auth failed")).when(mailSender).send(any(SimpleMailMessage.class));

        String payload = """
                {
                  "name": "Jane Doe",
                  "email": "jane@example.com",
                  "subject": "Support Request",
                  "message": "Testing error handling when SMTP fails."
                }
                """;

        mockMvc.perform(post("/api/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").value("Unable to deliver your message right now. Please try again later."));
    }
}
