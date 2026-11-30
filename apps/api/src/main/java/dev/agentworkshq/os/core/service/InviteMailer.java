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

/** Sends the invite link as plain text with a simple HTML alternative. */
@Slf4j
@Component
class InviteMailer {

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter
            .ofPattern("d MMMM yyyy, HH:mm 'UTC'", Locale.ENGLISH)
            .withZone(ZoneOffset.UTC);

    private static final String TEXT = """
            You have been invited to join %s on AgentWorks OS with the role %s.

            Accept the invite:
            %s

            The link expires on %s.
            If you did not expect this invite, you can ignore this message.
            """;

    private static final String HTML = """
            <!DOCTYPE html>
            <html lang="en">
            <body>
              <p>You have been invited to join <strong>%s</strong> on AgentWorks OS with the role \
            <strong>%s</strong>.</p>
              <p><a href="%s">Accept the invite</a></p>
              <p>The link expires on %s.</p>
              <p>If you did not expect this invite, you can ignore this message.</p>
            </body>
            </html>
            """;

    /** Everything the mail needs. It holds the raw token, so it is never logged or returned. */
    record InviteMail(Long inviteId, String recipient, String orgName, Role role, String token,
                      Instant expiresAt) {

        @Override
        public String toString() {
            return "InviteMail[inviteId=" + inviteId + "]";
        }
    }

    private final JavaMailSender mailSender;
    private final String from;
    private final String acceptUrl;

    InviteMailer(JavaMailSender mailSender, @Value("${app.mail.from}") String from,
                 @Value("${app.base-url}") String baseUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.acceptUrl = baseUrl.replaceAll("/+$", "") + "/invite/accept?token=";
    }

    /**
     * @return whether the mail server accepted the message. A failure is not passed on, because the
     *         invite exists either way and can be sent again.
     */
    boolean send(InviteMail mail) {
        String link = acceptUrl + mail.token();
        String expiry = EXPIRY_FORMAT.format(mail.expiresAt());
        // Line breaks in a name must not end up in a mail header.
        String orgName = mail.orgName().replaceAll("\\p{Cntrl}+", " ");
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            helper.setFrom(from);
            helper.setTo(mail.recipient());
            helper.setSubject("Invitation to join " + orgName);
            helper.setText(
                    TEXT.formatted(orgName, mail.role(), link, expiry),
                    HTML.formatted(escape(orgName), mail.role(), escape(link), expiry));
            mailSender.send(message);
            return true;
        } catch (MessagingException | MailException e) {
            // Only the type is logged: mail errors can quote addresses and message content.
            log.warn("Mail for invite {} could not be sent: {}", mail.inviteId(), e.getClass().getSimpleName());
            return false;
        }
    }

    private static String escape(String text) {
        return HtmlUtils.htmlEscape(text, StandardCharsets.UTF_8.name());
    }
}
