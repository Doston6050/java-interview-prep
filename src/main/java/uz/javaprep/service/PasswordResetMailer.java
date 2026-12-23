package uz.javaprep.service;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;
import uz.javaprep.config.PasswordResetProperties;

@Slf4j
@Component
public class PasswordResetMailer {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final PasswordResetProperties properties;
    private final String username;

    public PasswordResetMailer(ObjectProvider<JavaMailSender> mailSender, PasswordResetProperties properties,
                               @Value("${spring.mail.username:}") String username) {
        this.mailSender = mailSender;
        this.properties = properties;
        this.username = username == null ? "" : username.strip();
    }

    public boolean configured() {
        return !username.isEmpty() && mailSender.getIfAvailable() != null;
    }

    @Async
    public void send(String to, String name, String link) {
        if (!configured()) {
            log.warn("Mail is not configured (MAIL_USERNAME is empty). Password reset link for {}: {}", to, link);
            return;
        }
        JavaMailSender sender = mailSender.getObject();
        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(properties.mailFrom() == null ? username : properties.mailFrom(), "Java Interview Prep");
            helper.setTo(to);
            helper.setSubject("Parolni tiklash");
            helper.setText(text(name, link), html(name, link));
            sender.send(message);
            log.info("Password reset mail sent to {}", to);
        } catch (Exception e) {
            log.error("Password reset mail to {} failed: {}", to, e.getMessage());
        }
    }

    private String minutes() {
        return String.valueOf(properties.tokenTtl().toMinutes());
    }

    String text(String name, String link) {
        return """
                Salom, %s!

                Java Interview Prep akkauntingiz uchun parolni tiklash so'raldi.
                Yangi parol o'rnatish uchun quyidagi havolani oching (%s daqiqa amal qiladi):

                %s

                Agar bu so'rovni siz yubormagan bo'lsangiz, xatni e'tiborsiz qoldiring: parolingiz o'zgarmaydi.
                """.formatted(name, minutes(), link);
    }

    String html(String name, String link) {
        String safeName = HtmlUtils.htmlEscape(name);
        String safeLink = HtmlUtils.htmlEscape(link);
        return """
                <!DOCTYPE html>
                <html lang="uz">
                <body style="margin:0;padding:24px;background:#f6f7fb;font-family:Segoe UI,Roboto,Arial,sans-serif;color:#171a2b">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0">
                    <tr><td align="center">
                      <table role="presentation" width="480" cellpadding="0" cellspacing="0" style="max-width:480px;background:#ffffff;border-radius:14px;padding:28px">
                        <tr><td>
                          <h1 style="margin:0 0 12px;font-size:22px">Parolni tiklash</h1>
                          <p style="margin:0 0 12px">Salom, %s!</p>
                          <p style="margin:0 0 20px">Java Interview Prep akkauntingiz uchun parolni tiklash so'raldi. Havola %s daqiqa amal qiladi.</p>
                          <p style="margin:0 0 24px"><a href="%s" style="display:inline-block;background:#4f46e5;color:#ffffff;text-decoration:none;font-weight:600;padding:12px 22px;border-radius:10px">Yangi parol o'rnatish</a></p>
                          <p style="margin:0 0 8px;font-size:13px;color:#5b6078">Tugma ishlamasa, havolani brauzerga nusxalang:</p>
                          <p style="margin:0 0 20px;font-size:13px;word-break:break-all"><a href="%s" style="color:#4f46e5">%s</a></p>
                          <p style="margin:0;font-size:13px;color:#5b6078">Agar bu so'rovni siz yubormagan bo'lsangiz, xatni e'tiborsiz qoldiring: parolingiz o'zgarmaydi.</p>
                        </td></tr>
                      </table>
                    </td></tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, minutes(), safeLink, safeLink, safeLink);
    }
}
