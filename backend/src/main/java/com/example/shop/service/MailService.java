package com.example.shop.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.time.Year;

@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final java.util.regex.Pattern EMAIL = java.util.regex.Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final ObjectProvider<JavaMailSender> sender;
    private final String username;
    private final String from;
    private final boolean usable;
    private final boolean logCode;
    private final String brand;

    public MailService(ObjectProvider<JavaMailSender> sender,
                       @Value("${spring.mail.username:}") String username,
                       @Value("${spring.mail.password:}") String password,
                       @Value("${app.mail.from:}") String from,
                       @Value("${app.reset.log-code:false}") boolean logCode,
                       @Value("${app.brand.name:ShopEase}") String brand) {
        this.sender = sender;
        this.username = username == null ? "" : username.trim();
        this.from = from == null ? "" : from.trim();
        this.logCode = logCode;
        this.brand = brand == null || brand.isBlank() ? "ShopEase" : brand.trim();
        boolean validUser = EMAIL.matcher(this.username).matches();
        boolean hasPassword = password != null && !password.isBlank();
        this.usable = validUser && hasPassword;
        if (this.username.isEmpty()) {
            log.warn("MAIL: not configured (MAIL_USERNAME is empty). Reset codes will only be printed in this console.");
        } else if (!validUser) {
            log.error("MAIL: the mail username is \"{}\" - that is not an email address. A PowerShell $env: variable overrides "
                    + "application.properties. Run: Remove-Item Env:MAIL_USERNAME  (or open a NEW PowerShell window).", this.username);
        } else if (!hasPassword) {
            log.error("MAIL: the Gmail App Password (MAIL_PASSWORD) is empty.");
        } else {
            log.info("MAIL: configured, emails will be sent from {} via smtp.gmail.com (brand: {})", this.username, this.brand);
        }
    }

    /** Background mein chalta hai. Fail hone par sirf log hota hai (user ko pata na chale ki email exist karta hai ya nahi). */
    @Async
    public void sendResetCode(String to, String name, String code, long minutes) {
        if (logCode) {
            log.warn("DEV ONLY (app.reset.log-code=true): reset code for {} is {}  <- turn this off before going live", to, code);
        }
        JavaMailSender mailSender = sender.getIfAvailable();
        if (mailSender == null || !usable) {
            log.warn("MAIL NOT USABLE (read the MAIL: line printed at startup). Reset code for {} is {}", to, code);
            return;
        }
        try {
            ClassPathResource logo = new ClassPathResource("mail/logo.png");
            boolean hasLogo = logo.exists();
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
            h.setFrom(from.isEmpty() ? username : from, brand);
            h.setTo(to);
            h.setSubject("Your " + brand + " password reset code: " + code);
            String safeName = HtmlUtils.htmlEscape(name == null || name.isBlank() ? "there" : name);
            String text = "Hi " + (name == null || name.isBlank() ? "there" : name) + ",\n\nYour " + brand
                    + " password reset code is " + code + ".\nIt expires in " + minutes
                    + " minutes.\n\nIf you did not request this, ignore this email.\n\n- Team " + brand;
            h.setText(text, html(HtmlUtils.htmlEscape(brand), safeName, code, minutes, hasLogo));
            if (hasLogo) h.addInline("brandLogo", logo, "image/png"); // setText ke BAAD hi
            mailSender.send(msg);
            log.info("Password reset email sent to {}", to);
        } catch (MailAuthenticationException e) {
            log.error("MAIL FAILED: Gmail rejected the login. Use a 16-letter App Password (2-Step Verification must be ON), "
                    + "not your normal Gmail password. Details: {}", e.getMessage());
        } catch (MailException e) {
            log.error("MAIL FAILED: could not connect to smtp.gmail.com:587 (internet, firewall or antivirus?). Details: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("MAIL FAILED for {}", to, e);
        }
    }

    private static String html(String brand, String name, String code, long minutes, boolean hasLogo) {
        String logoCell = hasLogo
                ? "<td style=\"padding-right:12px\"><img src=\"cid:brandLogo\" width=\"46\" height=\"46\" alt=\"\" style=\"display:block;border-radius:10px\"></td>"
                : "";
        return """
                <div style="font-family:Arial,Helvetica,sans-serif;background:#f3f6fb;padding:24px">
                 <div style="max-width:480px;margin:0 auto;background:#ffffff;border-radius:16px;overflow:hidden;border:1px solid #e3e8f2">
                  <div style="background:#05070d;padding:20px 28px">
                   <table role="presentation" cellpadding="0" cellspacing="0" border="0"><tr>
                    %s
                    <td style="font-size:26px;font-weight:800;color:#ffffff;font-family:Arial,Helvetica,sans-serif">%s<span style="color:#ff8a00">.</span></td>
                   </tr></table>
                  </div>
                  <div style="padding:28px;color:#14213d">
                   <p style="margin:0 0 12px;font-size:16px">Hi %s,</p>
                   <p style="margin:0;font-size:15px;color:#5b6784">Use this code to reset your password:</p>
                   <div style="text-align:center;margin:24px 0">
                    <span style="display:inline-block;background:#fff4e5;border:1px dashed #ff8a00;border-radius:12px;padding:14px 26px;font-size:34px;letter-spacing:10px;font-weight:800">%s</span>
                   </div>
                   <p style="margin:0 0 8px;font-size:14px;color:#5b6784">This code expires in %d minutes and can be used only once.</p>
                   <p style="margin:0;font-size:14px;color:#5b6784">If you did not request this, you can safely ignore this email. Your password will not change.</p>
                  </div>
                  <div style="background:#f7f9fc;padding:14px 28px;font-size:12px;color:#8a93a8">&copy; %d %s. This is an automated message, please do not reply.</div>
                 </div>
                </div>
                """.formatted(logoCell, brand, name, code, minutes, Year.now().getValue(), brand);
    }
}
