package com.example.shop.service;

import java.net.URI;
import java.io.IOException;
import java.util.Objects;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Year;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.fasterxml.jackson.databind.ObjectMapper;

/** Email Brevo ke HTTP API se jata hai (Render free par SMTP ports block hote hain, isliye SMTP use nahi kiya). */
@Service
public class MailService {
    private static final Logger log = LoggerFactory.getLogger(MailService.class);
    private static final String BREVO_URL = "https://api.brevo.com/v3/smtp/email";

    private final String apiKey;
    private final String from;
    private final boolean logCode;
    private final @NonNull String brand;
    private final @NonNull String logoUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    public MailService(@Value("${app.brevo.api-key:}") String apiKey,
                       @Value("${app.mail.from:}") String from,
                       @Value("${app.reset.log-code:false}") boolean logCode,
                       @Value("${app.brand.name:ShopEase}") @Nullable String brand,
                       @Value("${app.brand.logo-url:}") @Nullable String logoUrl) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.from = from == null ? "" : from.trim();
        this.logCode = logCode;
        String resolvedBrand = Objects.requireNonNullElse(brand, "ShopEase");
        this.brand = Objects.requireNonNull(resolvedBrand.isBlank() ? "ShopEase" : resolvedBrand.trim());
        this.logoUrl = Objects.requireNonNull(Objects.requireNonNullElse(logoUrl, "").trim());
        if (this.apiKey.isEmpty() || this.from.isEmpty()) {
            log.warn("MAIL: BREVO_API_KEY or MAIL_FROM is empty. Emails will NOT be sent.");
        } else {
            log.info("MAIL: Brevo API configured, sender = {}", this.from);
        }
    }

    /** Background mein chalta hai. Fail hone par sirf log hota hai. */
    @Async
    public void sendResetCode(String to, String name, String code, long minutes) {
        sendCode(to, name, code, minutes, "password reset code",
                "Use this code to reset your password:",
                "If you did not request this, you can safely ignore this email. Your password will not change.");
    }

    /** Signup ke time email verify karne ka OTP. */
    @Async
    public void sendSignupCode(String to, String name, String code, long minutes) {
        sendCode(to, name, code, minutes, "verification code",
                "Use this code to verify your email and finish creating your account:",
                "If you did not try to sign up, you can safely ignore this email.");
    }

    private void sendCode(String to, String name, String code, long minutes, @NonNull String what,
                          @NonNull String intro, @NonNull String ignoreNote) {
        if (logCode) {
            log.warn("DEV ONLY (app.reset.log-code=true): {} for {} is {}", what, to, code);
        }
        if (apiKey.isEmpty() || from.isEmpty()) {
            log.warn("MAIL NOT CONFIGURED. Email not sent to {}", to);
            return;
        }
        try {
            String rawName = Objects.requireNonNullElse(name, "there");
            if (rawName.isBlank()) rawName = "there";
            String text = "Hi " + rawName + ",\n\nYour " + brand + " " + what + " is " + code
                    + ".\nIt expires in " + minutes + " minutes.\n\n" + ignoreNote + "\n\n- Team " + brand;
            String htmlBody = html(HtmlUtils.htmlEscape(brand), HtmlUtils.htmlEscape(rawName), code, minutes, logoUrl,
                    HtmlUtils.htmlEscape(intro), HtmlUtils.htmlEscape(ignoreNote));

            Map<String, Object> body = Map.of(
                    "sender", Map.of("name", brand, "email", from),
                    "to", List.of(Map.of("email", to, "name", rawName)),
                    "subject", "Your " + brand + " " + what + ": " + code,
                    "htmlContent", htmlBody,
                    "textContent", text);

            HttpRequest req = HttpRequest.newBuilder(URI.create(BREVO_URL))
                    .timeout(Duration.ofSeconds(20))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .header("accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                    .build();

            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() / 100 == 2) {
                log.info("{} email sent to {}", what, to);
            } else {
                log.error("BREVO FAILED (HTTP {}): {}", res.statusCode(), res.body());
            }
        } catch (IOException | IllegalArgumentException e) {
            log.error("MAIL FAILED for {}", to, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("MAIL FAILED for {}", to, e);
        }
    }

    private static String html(@NonNull String brand, @NonNull String name, String code, long minutes,
                               @NonNull String logoUrl, @NonNull String intro, @NonNull String ignoreNote) {
        String logoCell = logoUrl.isBlank()
                ? ""
                : "<td style=\"padding-right:12px\"><img src=\"" + HtmlUtils.htmlEscape(logoUrl)
                  + "\" width=\"46\" height=\"46\" alt=\"\" style=\"display:block;border-radius:10px\"></td>";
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
                   <p style="margin:0;font-size:15px;color:#5b6784">%s</p>
                   <div style="text-align:center;margin:24px 0">
                    <span style="display:inline-block;background:#fff4e5;border:1px dashed #ff8a00;border-radius:12px;padding:14px 26px;font-size:34px;letter-spacing:10px;font-weight:800">%s</span>
                   </div>
                   <p style="margin:0 0 8px;font-size:14px;color:#5b6784">This code expires in %d minutes and can be used only once.</p>
                   <p style="margin:0;font-size:14px;color:#5b6784">%s</p>
                  </div>
                  <div style="background:#f7f9fc;padding:14px 28px;font-size:12px;color:#8a93a8">&copy; %d %s. This is an automated message, please do not reply.</div>
                 </div>
                </div>
                """.formatted(logoCell, brand, name, intro, code, minutes, ignoreNote, Year.now().getValue(), brand);
    }
}