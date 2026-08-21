package com.satyam.resumetric.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Sends transactional email through Brevo's REST API.
 * Docs: https://developers.brevo.com/reference/sendtransacemail
 */
@Service
@Slf4j
public class EmailService {

    @Value("${brevo.api-key}")
    private String brevoApiKey;

    @Value("${brevo.sender-email}")
    private String senderEmail;

    @Value("${brevo.sender-name}")
    private String senderName;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    public void sendVerificationEmail(String toEmail, String toName, String token) {
        String verifyLink = frontendUrl + "/verify-email?token=" + token;
        String subject = "Verify your ResuMetric account";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: auto;">
                    <h2 style="color:#1f2937;">Welcome to ResuMetric, %s</h2>
                    <p>Confirm your email address to activate your account.</p>
                    <p>
                        <a href="%s" style="background:#2563eb;color:#fff;padding:10px 20px;
                           border-radius:6px;text-decoration:none;display:inline-block;">
                           Verify Email
                        </a>
                    </p>
                    <p style="color:#6b7280;font-size:13px;">This link expires in 30 minutes.
                    If you didn't create this account, ignore this email.</p>
                </div>
                """.formatted(toName, verifyLink);

        send(toEmail, toName, subject, html);
    }

    public void sendPasswordResetEmail(String toEmail, String toName, String token) {
        String resetLink = frontendUrl + "/reset-password?token=" + token;
        String subject = "Reset your ResuMetric password";
        String html = """
                <div style="font-family: Arial, sans-serif; max-width: 480px; margin: auto;">
                    <h2 style="color:#1f2937;">Password reset requested</h2>
                    <p>Click below to set a new password. This link expires in 30 minutes.</p>
                    <p>
                        <a href="%s" style="background:#2563eb;color:#fff;padding:10px 20px;
                           border-radius:6px;text-decoration:none;display:inline-block;">
                           Reset Password
                        </a>
                    </p>
                </div>
                """.formatted(resetLink);

        send(toEmail, toName, subject, html);
    }

    private void send(String toEmail, String toName, String subject, String html) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("sender", Map.of("name", senderName, "email", senderEmail));
            body.put("to", new Object[]{Map.of("email", toEmail, "name", toName)});
            body.put("subject", subject);
            body.put("htmlContent", html);

            HttpHeaders headers = new HttpHeaders();
            headers.set("api-key", brevoApiKey);
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<String> request = new HttpEntity<>(mapper.writeValueAsString(body), headers);
            restTemplate.postForEntity("https://api.brevo.com/v3/smtp/email", request, String.class);
        } catch (Exception e) {
            // Don't let a flaky mail provider break registration; log and move on.
            log.error("Failed to send email via Brevo to {}: {}", toEmail, e.getMessage());
        }
    }
}
