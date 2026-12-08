package dev.agentworkshq.os.core.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

/** Sends the password reset link as plain text with a simple HTML alternative. */
@Slf4j
@Component
class PasswordResetMailer {

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter
            .ofPattern("d MMMM yyyy, HH:mm 'UTC'", Locale.ENGLISH)
            .withZone(ZoneOffset.UTC);

    private static final String TEXT = """
            Hello %s,

            Set a new password for your AgentWorks OS account:
            %s

            The link works once and expires on %s.
            If you did not ask for it, you can ignore this message.
            """;

    private static final String HTML = """
            <!DOCTYPE html>
            <html lang="en">
            <body>
              <p>Hello %s,</p>
              <p><a href="%s">Set a new password</a> for your AgentWorks OS account.</p>
              <p>The link works once and expires on %s.</p>
              <p>If you did not ask for it, you can ignore this message.</p>
            </body>
            </html>
            """;

    /** Everything the mail needs. It holds the raw token, so it is never logged or returned. */
    record ResetMail(Long userId, String recipient, String name, String token, Instant expiresAt) {

        @Override
        public String toString() {
            return "ResetMail[userId=" + userId + "]";
        }
    }

    private final JavaMailSender mailSender;
    private final String from;
    private final String resetUrl;

    PasswordResetMailer(JavaMailSender mailSender, @Value("${app.mail.from}") String from,
                        @Value("${app.base-url}") String baseUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.resetUrl = baseUrl.replaceAll("/+$", "") + "/reset-password?token=";
    }

    void send(ResetMail mail) {
        String link = resetUrl + mail.token();
        String expiry = EXPIRY_FORMAT.format(mail.expiresAt());
        // A name must not add lines of its own.
        String name = MailText.singleLine(mail.name());
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(mail.recipient());
            helper.setSubject("Reset your AgentWorks OS password");
            helper.setText(TEXT.formatted(name, link, expiry), HTML.formatted(escape(name), escape(link), expiry));
            mailSender.send(message);
        } catch (MessagingException | MailException e) {
            // Only the type is logged: mail errors can quote addresses and message content.
            log.warn("Password reset mail for user {} could not be sent: {}", mail.userId(),
                    e.getClass().getSimpleName());
        }
    }

    private static String escape(String text) {
        return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
    }
}
