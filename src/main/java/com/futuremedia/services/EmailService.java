package com.futuremedia.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futuremedia.models.ContactUs;
import com.futuremedia.models.GatedDocument;
import com.futuremedia.models.GatedDocumentRequest;
import com.futuremedia.models.Language;
import com.futuremedia.models.MediaAudit;
import com.futuremedia.models.News;
import com.futuremedia.models.ShopbeatDemoRequest;
import com.futuremedia.models.Subscription;
import com.futuremedia.repositories.ContactUsRepository;
import com.futuremedia.repositories.GatedDocumentRequestRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private static final String NAVY = "#0a1550";
    private static final String RED = "#e3564e";
    private static final String MUTED = "#64748b";
    private static final String BODY = "#334155";
    private static final String ADDRESS = "Unit 42 &amp; 44, Hyper Motor City, Maxwell Street, Windhoek, Namibia";
    private static final String PHONE = "+264 83 000 1000";
    private static final String SALES_EMAIL = "sales@futuremedia.com.na";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12))
            .build();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private GatedDocumentRequestRepository gatedDocumentRequestRepository;

    @Autowired
    private ContactUsRepository contactUsRepository;

    @Value("${app.emailit.api-key:}")
    private String emailitApiKey;

    @Value("${app.emailit.api-url:https://api.emailit.com/v2/emails}")
    private String emailitApiUrl;

    @Value("${app.emailit.from:Future Media <noreply@futuremedianews.com.na>}")
    private String fromEmail;

    @Value("${app.contact.recipient}")
    private String contactRecipient;

    @Value("${app.logo.url}")
    private String logoUrl;

    @Value("${app.frontend.url}")
    private String frontendUrl;

    @Async("emailTaskExecutor")
    public void sendContactUsEmail(ContactUs contact) {
        try {
            sendHtmlEmail(
                    contactRecipient,
                    "New Contact Form — " + contact.getName(),
                    wrapEmail(
                            "New contact form",
                            "A website visitor asked the Future Media team to get in touch.",
                            detailTable(
                                    row("Name", escapeHtml(contact.getName()))
                                            + row("Email", mailLink(contact.getEmail()))
                                            + row("Telephone", escapeHtml(contact.getTelephone()))
                                            + row("Company", escapeHtml(displayValue(contact.getCompany())))
                                            + row("Brand", escapeHtml(contact.getBrand() != null ? contact.getBrand().getName() : "N/A"))
                                            + row("Sales", escapeHtml(contact.getSales() != null ? contact.getSales().getName() : "N/A"))
                                            + row("Service", escapeHtml(contact.getService() != null ? contact.getService().getName() : "N/A"))
                                            + row("Submitted", contact.getSubmittedDate() != null ? contact.getSubmittedDate().toString() : "")
                            ),
                            true
                    )
            );
            sendHtmlEmail(
                    contact.getEmail(),
                    "We received your message — Future Media",
                    wrapEmail(
                            "Thank you for contacting us",
                            "Hi " + escapeHtml(firstName(contact.getName())) + ", thanks for reaching out to Future Media. Our team has received your message and will get back to you shortly.",
                            infoCard("What happens next", "A member of our team will review your request and reply using the contact details you shared."),
                            false
                    )
            );
            contactUsRepository.findById(contact.getId()).ifPresent(saved -> {
                saved.setEmailSent(true);
                contactUsRepository.save(saved);
            });
        } catch (Exception e) {
            logMailFailure("contact form", contactRecipient, e);
        }
    }

    @Async("emailTaskExecutor")
    public void sendGatedDocumentEmail(GatedDocumentRequest request, GatedDocument document, String downloadUrl) {
        try {
            String description = document.getDescription() != null && !document.getDescription().isBlank()
                    ? "<p style=\"margin:0 0 20px;color:" + BODY + ";font-size:15px;line-height:1.7;\">"
                    + escapeHtml(document.getDescription()).replace("\n", "<br/>") + "</p>"
                    : "";
            String content = """
                    <p style="margin:0 0 8px;color:%s;font-size:15px;line-height:1.7;">Thank you for your interest in Future Media. Your document is ready:</p>
                    <p style="margin:0 0 18px;color:%s;font-size:20px;font-weight:700;">%s</p>
                    %s
                    <p style="text-align:center;margin:28px 0 18px;">%s</p>
                    <p style="margin:0;color:%s;font-size:13px;line-height:1.6;">If the button does not work, copy this link into your browser:<br/><a href="%s" style="color:%s;word-break:break-all;">%s</a></p>
                    """.formatted(
                    BODY, NAVY, escapeHtml(document.getTitle()), description,
                    ctaButton(downloadUrl, "Download document"),
                    MUTED, downloadUrl, RED, downloadUrl
            );
            sendHtmlEmail(request.getEmail(), "Your document from Future Media: " + document.getTitle(),
                    wrapEmail("Your document is ready", "Hi " + escapeHtml(firstName(request.getName())) + ",", content, false));
            gatedDocumentRequestRepository.findById(request.getId()).ifPresent(saved -> {
                saved.setEmailSent(true);
                gatedDocumentRequestRepository.save(saved);
            });
        } catch (Exception e) {
            logMailFailure("gated document", request.getEmail(), e);
        }
    }

    @Async("emailTaskExecutor")
    public void sendMediaAuditEmail(MediaAudit audit) {
        try {
            String campaignType = audit.getCampaignType();
            if ("Other".equals(campaignType) && audit.getCampaignTypeOther() != null && !audit.getCampaignTypeOther().isBlank()) {
                campaignType = "Other — " + audit.getCampaignTypeOther();
            }
            sendHtmlEmail(
                    contactRecipient,
                    "New Media Audit Request — " + audit.getCampaignName(),
                    wrapEmail(
                            "New media audit request",
                            "A client asked Future Media for a media audit.",
                            detailTable(
                                    row("Name", escapeHtml(audit.getName()))
                                            + row("Email", mailLink(audit.getEmail()))
                                            + row("Telephone", escapeHtml(audit.getTelephone()))
                                            + row("Company", escapeHtml(audit.getCompany()))
                                            + row("Campaign name", escapeHtml(audit.getCampaignName()))
                                            + row("Location", escapeHtml(displayValue(audit.getLocation())))
                                            + row("Business description", escapeHtml(displayValue(audit.getBusinessDescription())))
                                            + row("Campaign type", escapeHtml(displayValue(campaignType)))
                                            + row("Primary audience", escapeHtml(displayValue(audit.getPrimaryAudience())))
                                            + row("Current advertising", escapeHtml(displayValue(audit.getCurrentAdvertising())))
                                            + row("When they want to advertise", escapeHtml(displayValue(audit.getAdvertiseTimeline())))
                                            + row("Advertising budget", escapeHtml(displayValue(audit.getAdvertisingBudget())))
                                            + row("Additional details", escapeHtml(displayValue(audit.getAdditionalDetails())).replace("\n", "<br/>"))
                                            + row("Submitted", audit.getSubmittedDate() != null ? audit.getSubmittedDate().toString() : "")
                            ),
                            true
                    )
            );
            sendHtmlEmail(
                    audit.getEmail(),
                    "We received your media audit request — Future Media",
                    wrapEmail(
                            "Thanks for your media audit request",
                            "Hi " + escapeHtml(firstName(audit.getName())) + ", we have received your media audit request for <strong>" + escapeHtml(audit.getCampaignName()) + "</strong>.",
                            infoCard("What happens next", "Our team will review your brief and get back to you with next steps."),
                            false
                    )
            );
        } catch (Exception e) {
            logMailFailure("media audit", contactRecipient, e);
        }
    }

    @Async("emailTaskExecutor")
    public void sendShopbeatDemoEmail(ShopbeatDemoRequest request) {
        try {
            String inspiration = request.isHasSoundInspiration()
                    ? escapeHtml(request.getSoundInspiration() != null ? request.getSoundInspiration() : "").replace("\n", "<br/>")
                    : "No";
            sendHtmlEmail(
                    contactRecipient,
                    "New Shopbeat Demo Request — " + request.getName(),
                    wrapEmail(
                            "New Shopbeat demo request",
                            "A client asked for a Shopbeat demo.",
                            detailTable(
                                    row("Name", escapeHtml(request.getName()))
                                            + row("Email", mailLink(request.getEmail()))
                                            + row("Telephone", escapeHtml(request.getTelephone()))
                                            + row("Company", escapeHtml(request.getCompany()))
                                            + row("Feeling", escapeHtml(request.getFeeling() != null ? request.getFeeling().getName() : "N/A"))
                                            + row("Sound inspiration", request.isHasSoundInspiration() ? "Yes" : "No")
                                            + row("Inspiration details", inspiration)
                                            + row("Message", escapeHtml(displayValue(request.getMessage())).replace("\n", "<br/>"))
                                            + row("Submitted", request.getSubmittedDate() != null ? request.getSubmittedDate().toString() : "")
                            ),
                            true
                    )
            );
            sendHtmlEmail(
                    request.getEmail(),
                    "We received your Shopbeat demo request — Future Media",
                    wrapEmail(
                            "Thanks for your Shopbeat request",
                            "Hi " + escapeHtml(firstName(request.getName())) + ", thanks for asking about Shopbeat. Our team has your demo request.",
                            infoCard("What happens next", "We will be in touch soon to schedule a demo and talk through your in-store sound goals."),
                            false
                    )
            );
        } catch (Exception e) {
            logMailFailure("shopbeat demo", contactRecipient, e);
        }
    }

    @Async("emailTaskExecutor")
    public void sendWelcomeSubscriptionEmail(Subscription subscription) {
        try {
            boolean afrikaans = subscription.getLanguage() == Language.AFRIKAANS;
            String subject = afrikaans ? "Welkom by Future Media Nuusbrief" : "Welcome to the Future Media newsletter";
            String headline = afrikaans ? "Welkom by Future Media" : "Welcome to Future Media";
            String intro = afrikaans
                    ? "Hallo " + escapeHtml(subscription.getFullName()) + ", dankie dat jy vir ons nuusbrief ingeteken het."
                    : "Hello " + escapeHtml(subscription.getFullName()) + ", thank you for subscribing to our newsletter.";
            String body = afrikaans
                    ? "Jy sal die nuutste nuus, gebeurtenisse en opdaterings direk in jou posbus ontvang."
                    : "You will receive the latest news, events and updates straight to your inbox.";
            String cta = afrikaans ? "Besoek ons webwerf" : "Visit our website";
            sendHtmlEmail(subscription.getEmail(), subject, wrapEmail(
                    headline,
                    intro,
                    "<p style=\"margin:0 0 24px;color:" + BODY + ";font-size:15px;line-height:1.7;\">" + body + "</p>"
                            + "<p style=\"text-align:center;margin:0;\">" + ctaButton(frontendUrl, cta) + "</p>",
                    false
            ));
        } catch (Exception e) {
            logMailFailure("welcome subscription", subscription.getEmail(), e);
        }
    }

    public void sendNewsNewsletter(Subscription subscription, News news, String mediaAbsoluteUrl) {
        boolean afrikaans = subscription.getLanguage() == Language.AFRIKAANS;
        String subject = afrikaans ? "Nuusbrief: " + news.getTitle() : "Newsletter: " + news.getTitle();
        String greeting = afrikaans
                ? "Hallo " + escapeHtml(subscription.getFullName()) + ","
                : "Hello " + escapeHtml(subscription.getFullName()) + ",";
        String intro = afrikaans
                ? "Hier is die nuutste nuus van Future Media."
                : "Here is the latest from Future Media.";
        String readMore = afrikaans ? "Lees meer" : "Read more";
        String mediaBlock = "";
        if (mediaAbsoluteUrl != null && "IMAGE".equalsIgnoreCase(news.getMediaType())) {
            mediaBlock = "<img src=\"" + mediaAbsoluteUrl + "\" alt=\"" + escapeHtml(news.getTitle())
                    + "\" style=\"width:100%;max-height:320px;object-fit:cover;border-radius:12px;margin:0 0 22px;display:block;border:0;\"/>";
        }
        String content = """
                <p style="margin:0 0 8px;color:%s;font-size:14px;">%s</p>
                <p style="margin:0 0 20px;color:%s;font-size:15px;line-height:1.7;">%s</p>
                %s
                <h2 style="margin:0 0 14px;color:%s;font-size:24px;line-height:1.3;">%s</h2>
                <p style="margin:0 0 26px;color:%s;font-size:15px;line-height:1.7;">%s</p>
                <p style="text-align:center;margin:0;">%s</p>
                """.formatted(
                MUTED, greeting, BODY, intro, mediaBlock, NAVY, escapeHtml(news.getTitle()),
                BODY, escapeHtml(news.getDescription()).replace("\n", "<br/>"),
                ctaButton(frontendUrl.replaceAll("/$", "") + "/news.html", readMore)
        );
        sendHtmlEmail(subscription.getEmail(), subject, wrapEmail("Future Media newsletter", null, content, false));
    }

    /**
     * Java newsletter broadcast: loops every active subscriber and sends through Emailit.
     * Runs on the email executor so the API response is not blocked.
     */
    @Async("emailTaskExecutor")
    public void sendBulkNewsletter(List<Subscription> subscribers, News news, String mediaAbsoluteUrl) {
        if (subscribers == null || subscribers.isEmpty()) {
            System.out.println("No active subscribers for newsletter campaign.");
            return;
        }

        System.out.println("Starting async Java newsletter broadcast for news id=" + news.getId()
                + " to " + subscribers.size() + " subscribers...");

        int sent = 0;
        int failed = 0;
        for (Subscription subscriber : subscribers) {
            try {
                sendNewsNewsletter(subscriber, news, mediaAbsoluteUrl);
                sent++;
            } catch (Exception e) {
                failed++;
                System.err.println("Failed to send newsletter to " + subscriber.getEmail() + ": " + e.getMessage());
            }
        }
        System.out.println("Java newsletter broadcast completed. Sent=" + sent + ", Failed=" + failed);
    }

    public void sendMarketingEmail(String to, String subject, String htmlBody) {
        sendHtmlEmail(to, subject, htmlBody);
    }

    public void sendLoginPinEmail(String to, String fullName, String pin) {
        String content = """
                <p style="margin:0 0 18px;color:%s;font-size:15px;line-height:1.7;">Hi %s, use this 6-digit PIN to finish signing in to the Future Media admin console.</p>
                <p style="margin:0 0 18px;text-align:center;letter-spacing:.28em;font-size:34px;font-weight:800;color:%s;">%s</p>
                <p style="margin:0;color:%s;font-size:13px;line-height:1.6;">This PIN expires in 10 minutes. If you did not try to sign in, you can ignore this email.</p>
                """.formatted(BODY, escapeHtml(firstName(fullName)), NAVY, escapeHtml(pin), MUTED);
        sendHtmlEmail(to, "Your Future Media login PIN", wrapEmail("Your login PIN", null, content, false));
    }

    public void sendPasswordResetEmail(String to, String fullName, String resetUrl) {
        String content = """
                <p style="margin:0 0 22px;color:%s;font-size:15px;line-height:1.7;">Hi %s, a Super Admin asked you to set a new password for the Future Media admin console.</p>
                <p style="text-align:center;margin:0 0 22px;">%s</p>
                <p style="margin:0;color:%s;font-size:13px;line-height:1.6;">This link expires in 24 hours. If the button does not work, copy this link into your browser:<br/><a href="%s" style="color:%s;word-break:break-all;">%s</a></p>
                """.formatted(
                BODY, escapeHtml(firstName(fullName)), ctaButton(resetUrl, "Change Password"),
                MUTED, resetUrl, RED, resetUrl
        );
        sendHtmlEmail(to, "Change your Future Media password", wrapEmail("Change your password", null, content, false));
    }

    public void sendHtmlEmail(String to, String subject, String htmlBody) {
        if (emailitApiKey == null || emailitApiKey.isBlank()) {
            throw new RuntimeException("EMAILIT_API_KEY is missing. Add it to the .env file.");
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("from", fromEmail);
            payload.put("to", to);
            payload.put("subject", subject);
            payload.put("html", htmlBody);
            payload.put("text", htmlBody.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim());

            String body = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(emailitApiUrl))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + emailitApiKey.trim())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("Emailit API " + response.statusCode() + ": " + emailitError(response.body()));
            }
            System.out.println("Emailit accepted mail to " + to + " — " + subject);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Failed to send email: interrupted", e);
        } catch (Exception e) {
            throw new RuntimeException("Failed to send email: " + rootMailMessage(e), e);
        }
    }

    private String wrapEmail(String title, String intro, String content, boolean teamInbox) {
        String introBlock = intro == null || intro.isBlank()
                ? ""
                : "<p style=\"margin:0 0 22px;color:" + BODY + ";font-size:15px;line-height:1.7;\">" + intro + "</p>";
        String badge = teamInbox
                ? "<p style=\"margin:0 0 10px;color:" + RED + ";font-size:12px;font-weight:700;letter-spacing:.16em;text-transform:uppercase;\">Team inbox</p>"
                : "";
        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8"/>
                  <meta name="viewport" content="width=device-width, initial-scale=1.0"/>
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background:#eef2f7;font-family:Inter,Arial,Helvetica,sans-serif;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#eef2f7;padding:32px 12px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="600" cellspacing="0" cellpadding="0" style="width:100%%;max-width:600px;background:#ffffff;border-radius:18px;overflow:hidden;box-shadow:0 12px 36px rgba(10,21,80,.12);">
                          <tr>
                            <td style="background:%s;padding:28px 32px;text-align:center;">
                              <img src="%s" alt="Future Media" width="168" style="max-width:168px;height:auto;display:inline-block;border:0;"/>
                            </td>
                          </tr>
                          <tr>
                            <td style="height:4px;background:%s;font-size:0;line-height:0;">&nbsp;</td>
                          </tr>
                          <tr>
                            <td style="padding:34px 32px 28px;">
                              %s
                              <h1 style="margin:0 0 14px;color:%s;font-size:26px;line-height:1.25;font-weight:800;">%s</h1>
                              %s
                              %s
                            </td>
                          </tr>
                          <tr>
                            <td style="background:%s;padding:28px 32px;text-align:left;">
                              <img src="%s" alt="Future Media" width="110" style="max-width:110px;height:auto;display:block;margin:0 0 16px;border:0;opacity:.95;"/>
                              <p style="margin:0 0 8px;color:#ffffff;font-size:14px;font-weight:700;">Want to talk to sales?</p>
                              <p style="margin:0 0 14px;color:#d7e0ef;font-size:13px;line-height:1.7;">
                                %s<br/>
                                Phone: <a href="tel:+264830001000" style="color:#ffffff;text-decoration:none;">%s</a><br/>
                                Email: <a href="mailto:%s" style="color:#ffffff;text-decoration:none;">%s</a>
                              </p>
                              <p style="margin:0;color:#9fb0c9;font-size:12px;line-height:1.6;">Future Media &middot; Namibia</p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                escapeHtml(title),
                NAVY,
                logoUrl,
                RED,
                badge,
                NAVY,
                escapeHtml(title),
                introBlock,
                content,
                NAVY,
                logoUrl,
                ADDRESS,
                PHONE,
                SALES_EMAIL,
                SALES_EMAIL
        );
    }

    private String detailTable(String rows) {
        return """
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="border:1px solid #e2e8f0;border-radius:14px;overflow:hidden;border-collapse:separate;">
                  %s
                </table>
                """.formatted(rows);
    }

    private String infoCard(String title, String body) {
        return """
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background:#f8fafc;border:1px solid #e2e8f0;border-radius:14px;">
                  <tr>
                    <td style="padding:18px 20px;">
                      <p style="margin:0 0 8px;color:%s;font-size:14px;font-weight:700;">%s</p>
                      <p style="margin:0;color:%s;font-size:14px;line-height:1.7;">%s</p>
                    </td>
                  </tr>
                </table>
                """.formatted(NAVY, escapeHtml(title), BODY, body);
    }

    private String row(String label, String value) {
        return """
                <tr>
                  <td style="padding:12px 16px;width:34%%;background:#f8fafc;border-bottom:1px solid #e2e8f0;color:%s;font-size:13px;font-weight:700;vertical-align:top;">%s</td>
                  <td style="padding:12px 16px;background:#ffffff;border-bottom:1px solid #e2e8f0;color:%s;font-size:14px;line-height:1.6;">%s</td>
                </tr>
                """.formatted(NAVY, label, BODY, value);
    }

    private String ctaButton(String href, String label) {
        return "<a href=\"" + href + "\" style=\"display:inline-block;background:" + RED
                + ";color:#ffffff;text-decoration:none;padding:14px 28px;border-radius:999px;font-size:15px;font-weight:700;\">"
                + escapeHtml(label) + "</a>";
    }

    private String mailLink(String email) {
        String safe = escapeHtml(email);
        return "<a href=\"mailto:" + safe + "\" style=\"color:" + RED + ";text-decoration:none;\">" + safe + "</a>";
    }

    private String emailitError(String body) {
        try {
            JsonNode node = objectMapper.readTree(body);
            if (node.has("message")) return node.get("message").asText();
            if (node.has("error")) return node.get("error").asText();
        } catch (Exception ignored) {
        }
        return body == null || body.isBlank() ? "unknown error" : body;
    }

    private void logMailFailure(String kind, String to, Exception e) {
        System.err.println("Failed to send " + kind + " email to " + to + ": " + rootMailMessage(e));
        e.printStackTrace();
    }

    private String rootMailMessage(Throwable e) {
        Throwable current = e;
        String message = e.getMessage();
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
            if (current.getMessage() != null && !current.getMessage().isBlank()) {
                message = current.getMessage();
            }
        }
        return message;
    }

    private String displayValue(String value) {
        return value == null || value.isBlank() ? "N/A" : value;
    }

    private String firstName(String fullName) {
        if (fullName == null || fullName.isBlank()) {
            return "there";
        }
        String trimmed = fullName.trim();
        int space = trimmed.indexOf(' ');
        return space > 0 ? trimmed.substring(0, space) : trimmed;
    }

    private String escapeHtml(String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
