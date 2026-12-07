package com.futuremedia.config;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.futuremedia.models.*;
import com.futuremedia.repositories.*;
import com.futuremedia.services.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.*;

@Component
public class WebsiteContentSeeder {

    private static final Logger log = LoggerFactory.getLogger(WebsiteContentSeeder.class);

    @Autowired private TestimonialRepository testimonialRepository;
    @Autowired private GalleryCategoryRepository galleryCategoryRepository;
    @Autowired private GalleryRepository galleryRepository;
    @Autowired private OfferCategoryRepository offerCategoryRepository;
    @Autowired private OfferRepository offerRepository;
    @Autowired private ConferenceSettingsRepository conferenceSettingsRepository;
    @Autowired private ConferenceHighlightRepository conferenceHighlightRepository;
    @Autowired private InsightSettingsRepository insightSettingsRepository;
    @Autowired private InsightMetricRepository insightMetricRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private AccessRoleRepository accessRoleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private NewsRepository newsRepository;
    @Autowired private FileStorageService fileStorageService;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PlatformTransactionManager transactionManager;

    @Value("${app.super-admin.email}")
    private String superAdminEmail;

    private final Map<String, String> uploaded = new HashMap<>();

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        Thread thread = new Thread(this::seed, "website-content-seed");
        thread.setDaemon(true);
        thread.start();
    }

    private void seed() {
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> seedAll());
            log.info("Website content seed finished");
        } catch (Exception e) {
            log.error("Website content seed failed: {}", e.getMessage(), e);
        }
    }

    private void seedAll() {
        seedAccess();
        Path root = publicRoot();
        if (testimonialRepository.count() == 0) seedTestimonials(root);
        if (galleryCategoryRepository.count() == 0) seedGallery(root);
        if (offerRepository.count() == 0) seedOffers(root);
        refreshDigitalOffers(root);
        if (conferenceHighlightRepository.count() == 0) seedConference(root);
        if (insightMetricRepository.count() == 0) seedInsights(root);
        if (newsRepository.count() == 0) seedNews(root);
        refreshAudienceTag();
    }

    private void refreshAudienceTag() {
        String previous = "Your brand’s connection to more than 2.5 million Namibians.";
        String next = "Your brand’s connection to more than 2+ million Namibians.";
        insightSettingsRepository.findAll().stream().findFirst().ifPresent(settings -> {
            if (previous.equals(settings.getLandingTag())) {
                settings.setLandingTag(next);
                insightSettingsRepository.save(settings);
            }
        });
    }

    private void seedAccess() {
        if (departmentRepository.count() == 0) {
            saveDepartment("Sales", "Offers, enquiries and client conversations");
            saveDepartment("Content", "News, gallery, testimonials and banners");
            saveDepartment("Events", "Conferences and event requests");
            saveDepartment("Audience", "Insights and media audits");
        }
        if (accessRoleRepository.count() == 0) {
            saveRole("Sales", "Offers and incoming enquiries",
                    "advertise.offers", "advertise.enquiries", "brands.catalog", "contacts.inbox", "leads.manage");
            saveRole("Content editor", "Pages and published stories",
                    "home.testimonials", "news.manage", "gallery.manage", "banners.manage");
            saveRole("Events", "Conference page and forms",
                    "conferences.content", "conferences.requests");
            saveRole("Insights", "Audience statistics and audits",
                    "insights.content", "insights.audits");
        }
    }

    private void seedTestimonials(Path root) {
        quote(root, "Capricorn Asset Management", "After nine years with Future Media, the service and after-sales care still set the standard for our media partnerships.", "/assets/Testimonials/bank%20Windoek.png", 1);
        quote(root, "Michelle McLean-Bailey", "They understand brand, audience and timing and deliver every campaign with care and clarity.", "/assets/Testimonials/Michelle%20McLean.png", 2);
        quote(root, "Broll Namibia", "On timeline, budget and results, Future Media consistently exceeds what we ask for.", "/assets/Testimonials/broll.png", 3);
        quote(root, "FNB", "Future Media helps us reach the right Namibian audiences with clear planning and strong flighting.", "/assets/Testimonials/fnb.png", 4);
        quote(root, "KCF", "A partner who moves fast, stays on brand, and keeps our campaigns sharp across radio and digital.", "/assets/Testimonials/kcf.webp", 5);
        quote(root, "Nedbank", "From Future of Business to day-to-day media, the Future Media team delivers with professionalism.", "/assets/Testimonials/nedbank_logo.webp", 6);
        quote(root, "Paratus", "Reliable media counsel and creative execution. Future Media makes complex briefs feel simple.", "/assets/Testimonials/paratus.webp", 7);
    }

    private void quote(Path root, String name, String text, String logo, int order) {
        Testimonial item = new Testimonial();
        item.setName(name);
        item.setQuote(text);
        item.setLogoUrl(upload(root, logo, "testimonials"));
        item.setSortOrder(order);
        item.setActive(true);
        testimonialRepository.save(item);
    }

    private void seedGallery(Path root) {
        User owner = userRepository.findByEmail(superAdminEmail.toLowerCase(Locale.ROOT))
                .or(() -> userRepository.findByEmail(superAdminEmail))
                .orElse(null);
        if (owner == null) {
            log.warn("Skipping gallery seed, super admin user was not found");
            return;
        }
        album(root, owner, "Nedbank IMC Conference 2025", "Highlights from Namibia’s flagship IMC gathering.", "NEDBANK_IMC_CONFERENCE_2025", 1);
        album(root, owner, "Future Media Client Function 2025", "Celebrating partners, brands and the year behind us.", "2025_FUTUREMEDIA_CLIENT_FUNCTION", 2);
        album(root, owner, "99FM", "Moments from Namibia’s boldest radio brand.", "99fm", 3);
    }

    private void album(Path root, User owner, String name, String blurb, String folder, int order) {
        GalleryCategory category = new GalleryCategory();
        category.setName(name);
        category.setBlurb(blurb);
        category.setSortOrder(order);
        category = galleryCategoryRepository.save(category);
        if (root == null) return;
        Path dir = root.resolve("assets").resolve(folder);
        if (!Files.isDirectory(dir)) return;
        try (var files = Files.list(dir)) {
            List<Path> images = files.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().matches("(?i).+\\.(jpe?g|png|webp|gif)$"))
                    .filter(path -> !path.getFileName().toString().toUpperCase(Locale.ROOT).startsWith("IMG-"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString(), String.CASE_INSENSITIVE_ORDER))
                    .toList();
            for (Path image : images) {
                Gallery gallery = new Gallery();
                gallery.setTitle(name);
                gallery.setCategory(category);
                gallery.setCreatedBy(owner);
                gallery.setImagePath(upload(root, "/assets/" + folder + "/" + image.getFileName(), "gallery"));
                galleryRepository.save(gallery);
            }
        } catch (Exception e) {
            log.warn("Gallery folder {} could not be read: {}", folder, e.getMessage());
        }
    }

    private void seedOffers(Path root) {
        Map<String, OfferCategory> categories = new LinkedHashMap<>();
        categories.put("broadcast", category("broadcast", "Broadcast", 1));
        categories.put("digital", category("digital", "Digital", 2));
        categories.put("outdoor", category("outdoor", "Outdoor", 3));
        categories.put("promotion", category("promotion", "Promotion", 4));
        categories.put("conference", category("conference", "Conference", 5));
        seedBroadcastOffers(root, categories.get("broadcast"));
        extra(root, categories.get("digital"), "propertynews", "Property News", "Property News", "Reach buyers, agents and developers.", "/assets/Logos/fm_web_scroll_propnews.png", "contain", "Connect with people exploring homes, developments and the property market through Property News online.", "A placement for property audiences.\nYour brand beside market news and listings.");
        extra(root, categories.get("outdoor"), "promobasket", "PromoBasket", "PromoBasket Gazebos", "A branded stand people can find.", "/assets/Logos/fm_web_scroll_promo.png", "contain", "Branded gazebos for activations, exhibitions and launches, so your stand is easy to see and easy to walk up to.", "A branded outdoor structure.\nA clear meeting point at the event.");
        extra(root, categories.get("outdoor"), "promobasket", "PromoBasket", "Apparel and Merch", "Event wear that travels with your team.", "/assets/Logos/fm_web_scroll_promo.png", "contain", "Matching apparel and merchandise so your team is easy to spot at events, roadshows and brand days.", "Branded apparel for your team.\nMerchandise guests can take away.");
        extra(root, categories.get("outdoor"), "promobasket", "PromoBasket", "Stationery Sets", "Notebooks and desk kits for the room.", "/assets/Logos/fm_web_scroll_promo.png", "contain", "Notebooks, folders and desk kits that carry your brand through conferences and client meetings.", "A branded stationery set.\nA useful item people keep after the event.");
        extra(root, categories.get("outdoor"), "promobasket", "PromoBasket", "Activation Kits", "A full kit for roadshows and brand days.", "/assets/Logos/fm_web_scroll_promo.png", "contain", "A PromoBasket bundle for roadshows and brand days, bringing the stand, the team look and the take-home pieces together.", "One kit for the activation.\nGazebo, apparel and promotional pieces planned together.");
        extra(root, categories.get("conference"), "future-of-business", "Future of Business", "Conference Offer", "Sponsor the room and meet the delegates.", "/assets/conference/slide1.webp", "cover", "Sponsor Future of Business and put your brand in front of the people shaping business in Namibia, from the stage to the delegate pack.", "Brand presence in the conference room.\nA direct introduction to delegates.");
        extra(root, categories.get("conference"), "conferences", "Conferences", "Buy a Ticket", "Reserve a seat at the next event.", "/assets/conference/slide2.webp", "cover", "Reserve your seat at the next Future Media conference and spend the day with speakers, sponsors and the business community.", "A reserved seat.\nAccess to the conference programme.");
        extra(root, categories.get("conference"), "conferences", "Conferences", "Book a Table", "Bring your team or host your clients.", "/assets/conference/slide3.webp", "cover", "Book a table and bring your team, or host clients, at the next Future Media conference.", "A hosted table.\nSeats for your team or guests.");
        extra(root, categories.get("promotion"), "future-media", "Future Media", "Media Audit", "A read on where your brand should be.", "/assets/landingpage_image.webp", "cover", "A media audit that looks at where your brand shows up now and where the next campaign should sit across radio, television, digital and events.", "A clear view of your current mix.\nA recommendation for the next step.");
        extra(root, categories.get("promotion"), "future-media", "Future Media", "Newsletter Offer", "Weekly media notes, straight to the inbox.", "/assets/news/news01.webp", "cover", "A place in the Future Media newsletter for readers who follow campaigns, conferences and brand news across Namibia.", "A note in the newsletter.\nA direct line to subscribers.");
        extra(root, categories.get("promotion"), "advertise", "Advertise", "Audio Production", "Broadcast-ready radio spots, under one roof.", "/assets/Brandlogos/99fm.webp", "contain", "Write, record and finish radio commercials that are ready to flight across the Future Media stations.", "A produced radio commercial.\nA spot ready for broadcast.");
        extra(root, categories.get("promotion"), "oneafrica", "One Africa", "Video for One Africa", "Graphic ads, motion and full advert shoots.", "/assets/Brandlogos/oneafrica.webp", "contain", "Video for One Africa, from graphic ads and motion pieces to a full advert shoot, ready for television and digital.", "A video made for television.\nA cut you can also use on digital.");
    }

    private void refreshDigitalOffers(Path root) {
        OfferCategory digital = offerCategoryRepository.findBySlug("digital").orElse(null);
        if (digital == null) return;
        String[][] specs = {
                {"specials", "Specials.na", "List Your Offers", "Get seen by thousands of Namibian deal-seekers.", "Your offers in front of shoppers looking for deals.\nA listing on Specials.na.", "/assets/Logos/fm_web_scroll_specials.png"},
                {"specials", "Specials.na", "Specials.na Activation", "Let our team engage with shoppers at your premises.", "A Specials.na team at your store.\nShoppers engaged where they buy.", "/assets/Logos/fm_web_scroll_specials.png"},
                {"specials", "Specials.na", "Shopper Report", "Ask Namibian shoppers about their preferences & perspectives.", "Shopper preferences and perspectives.\nA report you can use for the next campaign.", "/assets/Logos/fm_web_scroll_specials.png"},
                {"shopbeat", "Shop Beat", "Book a demo", "Hear and see Shop Beat in action in your store.", "A demo in your store.\nHear how Shop Beat sounds on site.", "/assets/Logos/fm_web_scroll_shopbeat.png"},
                {"shopbeat", "Shop Beat", "Silver Production Bundle", "5 x audio messages tailored to your store or promotions.", "Five audio messages.\nWritten for your store or promotions.", "/assets/Logos/fm_web_scroll_shopbeat.png"},
                {"shopbeat", "Shop Beat", "Gold Production Bundle", "10 x audio messages tailored to your store or promotions.", "Ten audio messages.\nWritten for your store or promotions.", "/assets/Logos/fm_web_scroll_shopbeat.png"},
                {"entryfy", "Entryfy", "Gamification", "Engage audiences with a fun game customized to look and feel like your brand.", "A game in your brand's look and feel.\nA reason for audiences to stay and play.", "/assets/Logos/fm_web_scroll_entryfy.png"},
                {"entryfy", "Entryfy", "WhatsApp Bot Entry", "Easy, low-friction competition entries.", "Entries through WhatsApp.\nA simple way into the competition.", "/assets/Logos/fm_web_scroll_entryfy.png"},
                {"entryfy", "Entryfy", "Receipt Validation", "Automated validation of receipts into 'buy & win' contests.", "Receipts checked automatically.\nA buy-and-win contest without manual sorting.", "/assets/Logos/fm_web_scroll_entryfy.png"}
        };
        List<String> brands = List.of("specials", "shopbeat", "entryfy");
        List<Offer> existing = offerRepository.findAll();
        int replaced = (int) existing.stream().filter(offer -> brands.contains(offer.getBrandKey())).count();
        int start = existing.stream().filter(offer -> brands.contains(offer.getBrandKey())).mapToInt(Offer::getSortOrder).min()
                .orElse(existing.stream().mapToInt(Offer::getSortOrder).max().orElse(0) + 1);
        int extraSlots = Math.max(0, specs.length - replaced);
        if (extraSlots > 0) {
            for (Offer offer : existing) {
                if (!brands.contains(offer.getBrandKey()) && offer.getSortOrder() >= start) {
                    offer.setSortOrder(offer.getSortOrder() + extraSlots);
                    offerRepository.save(offer);
                }
            }
        }
        Set<String> keep = new LinkedHashSet<>();
        int order = start;
        for (String[] spec : specs) {
            String slug = spec[0] + "-" + offerSlug(spec[2]);
            keep.add(slug);
            Offer row = offerRepository.findBySlug(slug).orElseGet(Offer::new);
            String picture = row.getImageUrl();
            if (picture == null || picture.isBlank() || picture.startsWith("/assets/")) {
                picture = upload(root, spec[5], "offers");
            }
            row.setSlug(slug);
            row.setCategory(digital);
            row.setBrandKey(spec[0]);
            row.setBrandName(spec[1]);
            row.setBrandLogoUrl(picture);
            row.setTitle(spec[2]);
            row.setSubtitle(spec[3]);
            row.setDescription(spec[3]);
            row.setBenefits(spec[4]);
            row.setImageUrl(picture);
            row.setFit("contain");
            row.setPublished(true);
            row.setSortOrder(order++);
            offerRepository.save(row);
        }
        for (Offer offer : offerRepository.findAll()) {
            if (brands.contains(offer.getBrandKey()) && !keep.contains(offer.getSlug())) {
                offerRepository.delete(offer);
            }
        }
    }

    private void seedBroadcastOffers(Path root, OfferCategory category) {
        Path json = jsonFile();
        if (json == null) {
            log.warn("Sponsorship offers file was not found, broadcast offers were not seeded");
            return;
        }
        try {
            JsonNode brands = objectMapper.readTree(json.toFile()).path("brands");
            int order = 1;
            for (JsonNode brand : brands) {
                String brandId = brand.path("id").asText();
                String brandName = brand.path("name").asText();
                String logo = upload(root, "/assets/offers/logos/" + brandId + ".webp", "offers");
                for (JsonNode offer : brand.path("offers")) {
                    String title = offer.path("title").asText().replace("&amp;", "&");
                    String desc = offer.path("desc").asText("");
                    Offer row = new Offer();
                    row.setSlug(unique(brandId + "-" + offerSlug(title)));
                    row.setCategory(category);
                    row.setBrandKey(brandId);
                    row.setBrandName(brandName);
                    row.setBrandLogoUrl(logo);
                    row.setTitle(title);
                    row.setSubtitle(shortLine(desc.isBlank() ? offer.path("when").asText("") : desc));
                    row.setDescription(desc);
                    row.setWhenText(offer.path("when").asText(""));
                    row.setWithHost(offer.path("withHost").asText(""));
                    row.setPrime(offer.path("prime").asText(""));
                    StringBuilder benefits = new StringBuilder();
                    for (JsonNode benefit : offer.path("benefits")) {
                        if (benefits.length() > 0) benefits.append('\n');
                        benefits.append(benefit.asText());
                    }
                    row.setBenefits(benefits.toString());
                    String image = offer.path("image").asText("");
                    row.setImageUrl(image.isBlank() ? logo : upload(root, image, "offers"));
                    row.setFit(image.isBlank() ? "contain" : "cover");
                    row.setPublished(true);
                    row.setSortOrder(order++);
                    offerRepository.save(row);
                }
            }
        } catch (Exception e) {
            log.warn("Broadcast offers could not be seeded: {}", e.getMessage());
        }
    }

    private void extra(Path root, OfferCategory category, String brandKey, String brand, String title, String subtitle,
                       String image, String fit, String description, String benefits) {
        Offer row = new Offer();
        row.setSlug(unique(brandKey + "-" + offerSlug(title)));
        row.setCategory(category);
        row.setBrandKey(brandKey);
        row.setBrandName(brand);
        row.setBrandLogoUrl(upload(root, image, "offers"));
        row.setTitle(title);
        row.setSubtitle(subtitle);
        row.setDescription(description);
        row.setBenefits(benefits);
        row.setImageUrl(row.getBrandLogoUrl());
        row.setFit(fit);
        row.setPublished(true);
        row.setSortOrder((int) offerRepository.count() + 1);
        offerRepository.save(row);
    }

    private void seedConference(Path root) {
        if (conferenceSettingsRepository.count() == 0) {
            ConferenceSettings settings = new ConferenceSettings();
            settings.setTitle("Where Namibia’s Business Community Meets");
            settings.setSubtitle("Join us for the PropertyNews NamProp Conference | 17 February 2027");
            settings.setDescription("Meet the people shaping Namibia’s property market. Hear from industry speakers, explore what’s changing in the sector and connect with people working and investing in property.");
            settings.setTicketUrl("/contact.html");
            conferenceSettingsRepository.save(settings);
        }
        highlight(root, "Nedbank Future of Business 2027", "Conference", "Namibia’s flagship business conference with keynotes, panels and networking.", "/assets/conference/slide1.webp", 1);
        highlight(root, "PropertyNews NamProp Conference", "Conference", "Developers, agents, banks and conveyancers unpack Namibia’s property market.", "/assets/event/event2.webp", 2);
        highlight(root, "Flight Club 2027", "Breakfast", "An invitation-only series where founders and decision makers trade ideas.", "/assets/event/event3.webp", 3);
    }

    private void highlight(Path root, String title, String tag, String summary, String image, int order) {
        ConferenceHighlight item = new ConferenceHighlight();
        item.setTitle(title);
        item.setTag(tag);
        item.setSummary(summary);
        item.setImageUrl(upload(root, image, "conferences"));
        item.setLinkUrl("/contact.html");
        item.setSortOrder(order);
        item.setActive(true);
        conferenceHighlightRepository.save(item);
    }

    private void seedNews(Path root) {
        User owner = userRepository.findByEmail(superAdminEmail.toLowerCase(Locale.ROOT))
                .or(() -> userRepository.findByEmail(superAdminEmail))
                .orElse(null);
        if (owner == null) {
            log.warn("Skipping news seed, super admin user was not found");
            return;
        }
        story(root, owner, "Future of Business 2026 sells out its first day", "Nedbank Future of Business returns with record sponsor interest.", "/assets/news/news01.webp");
        story(root, owner, "99FM takes the Conversation Café on the road", "Live broadcasts, giveaways and street interviews across Windhoek.", "/assets/news/news02.webp");
        story(root, owner, "Fresh FM and Omulunga campaigns draw the crowds", "Brand activations connect advertisers to northern Namibia.", "/assets/news/news03.webp");
    }

    private void story(Path root, User owner, String title, String description, String image) {
        News item = new News();
        item.setTitle(title);
        item.setDescription(description);
        item.setMediaPath(upload(root, image, "news"));
        item.setMediaType("IMAGE");
        item.setCreatedBy(owner);
        item.setApprovedBy(owner);
        item.setApprovalStatus(ApprovalStatus.APPROVED);
        newsRepository.save(item);
    }

    private void seedInsights(Path root) {
        if (insightSettingsRepository.count() == 0) {
            InsightSettings settings = new InsightSettings();
            settings.setLandingTitle("How Namibia Listens and Watches");
            settings.setLandingTag("Your brand’s connection to more than 2+ million Namibians.");
            settings.setLandingBody("Radio remains Namibia’s first choice for media. Explore what Namibians listen to and watch, where each station and channel reaches, and which audiences tune in. Use these insights to choose the right mix of radio and television for your next campaign.");
            settings.setPeriod("Apr to Jun 2026");
            settings.setAudienceLabel("2.53M");
            settings.setEngagementLabel("2.46M");
            settings.setPlaysLabel("7.43M");
            settings.setSourceLine("Sources: MediaMetrics™ 2025, Google & Social Analytics, Jul to Sep 2026");
            insightSettingsRepository.save(settings);
        }
        String omulunga = upload(root, "/assets/insights/omulunga.png", "insights");
        String oneAfrica = upload(root, "/assets/insights/oneafrica.png", "insights");
        String fresh = upload(root, "/assets/insights/fresh.png", "insights");
        String fm99 = upload(root, "/assets/insights/99fm.png", "insights");
        String wave = upload(root, "/assets/insights/radiowave.png", "insights");
        String nova = upload(root, "/assets/insights/nova.png", "insights");
        metric("AUDIENCE", "Omulunga", 876915, "#196232", omulunga, 1);
        metric("AUDIENCE", "One Africa", 837602, "#ff4d00", oneAfrica, 2);
        metric("AUDIENCE", "Fresh FM", 291371, "#ee2d2e", fresh, 3);
        metric("AUDIENCE", "99 FM", 276313, "#e4007e", fm99, 4);
        metric("AUDIENCE", "Radiowave", 173645, "#ffc423", wave, 5);
        metric("AUDIENCE", "Nova FM", 74154, "#1c8dc6", nova, 6);
        metric("ENGAGEMENT", "Omulunga", 1545736, "#196232", omulunga, 1);
        metric("ENGAGEMENT", "Fresh FM", 368291, "#ee2d2e", fresh, 2);
        metric("ENGAGEMENT", "Radiowave", 184294, "#ffc423", wave, 3);
        metric("ENGAGEMENT", "One Africa", 145493, "#ff4d00", oneAfrica, 4);
        metric("ENGAGEMENT", "Nova FM", 121223, "#1c8dc6", nova, 5);
        metric("ENGAGEMENT", "99FM", 94313, "#e4007e", fm99, 6);
        metric("PLAYS", "Radiowave", 357143, "#ffc423", wave, 1);
        metric("PLAYS", "Omulunga", 5003732, "#196232", omulunga, 2);
        metric("PLAYS", "Fresh FM", 443240, "#ee2d2e", fresh, 3);
        metric("PLAYS", "Nova FM", 296393, "#1c8dc6", nova, 4);
        metric("PLAYS", "99 FM", 297503, "#e4007e", fm99, 5);
        metric("PLAYS", "One Africa", 1033870, "#ff4d00", oneAfrica, 6);
    }

    private void metric(String kind, String name, long value, String color, String logo, int order) {
        InsightMetric metric = new InsightMetric();
        metric.setKind(kind);
        metric.setName(name);
        metric.setMetricValue(value);
        metric.setColor(color);
        metric.setLogoUrl(logo);
        metric.setSortOrder(order);
        insightMetricRepository.save(metric);
    }

    private OfferCategory category(String slug, String label, int order) {
        OfferCategory category = new OfferCategory();
        category.setSlug(slug);
        category.setLabel(label);
        category.setSortOrder(order);
        return offerCategoryRepository.save(category);
    }

    private void saveDepartment(String name, String description) {
        Department department = new Department();
        department.setName(name);
        department.setDescription(description);
        departmentRepository.save(department);
    }

    private void saveRole(String name, String description, String... permissions) {
        AccessRole role = new AccessRole();
        role.setName(name);
        role.setDescription(description);
        role.setPermissions(new HashSet<>(Arrays.asList(permissions)));
        accessRoleRepository.save(role);
    }

    private String upload(Path root, String webPath, String folder) {
        if (webPath == null || webPath.isBlank()) return webPath;
        if (uploaded.containsKey(webPath)) return uploaded.get(webPath);
        String stored = webPath;
        try {
            if (root != null) {
                String relative = URLDecoder.decode(webPath.startsWith("/") ? webPath.substring(1) : webPath, StandardCharsets.UTF_8);
                Path file = root.resolve(relative);
                if (Files.isRegularFile(file)) {
                    stored = fileStorageService.storeBytes(Files.readAllBytes(file), folder, file.getFileName().toString());
                }
            }
        } catch (Exception e) {
            log.warn("Kept local path for {}: {}", webPath, e.getMessage());
            stored = webPath;
        }
        uploaded.put(webPath, stored);
        return stored;
    }

    private String unique(String base) {
        String slug = base;
        int n = 2;
        while (offerRepository.existsBySlug(slug)) {
            slug = base + "-" + n++;
        }
        return slug;
    }

    private String offerSlug(String title) {
        String value = title.replaceAll("(?i)&amp;", " and ").replace("&", " and ");
        value = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }

    private String shortLine(String text) {
        String sentence = text.replaceAll("\\s+", " ").trim().split("(?<=\\.)\\s")[0];
        return sentence.length() > 88 ? sentence.substring(0, 85).trim() + "…" : sentence;
    }

    private Path publicRoot() {
        List<Path> options = List.of(
                Path.of("frontend", "future_main_web_final", "public"),
                Path.of("..", "frontend", "future_main_web_final", "public"),
                Path.of("C:/futuremediamainwebsite/frontend/future_main_web_final/public")
        );
        for (Path option : options) {
            if (Files.isDirectory(option)) return option.toAbsolutePath();
        }
        log.warn("Frontend public folder was not found. Existing pictures stay on their site paths.");
        return null;
    }

    private Path jsonFile() {
        List<Path> options = List.of(
                Path.of("frontend", "future_main_web_final", "src", "data", "sponsorship-offers.json"),
                Path.of("..", "frontend", "future_main_web_final", "src", "data", "sponsorship-offers.json"),
                Path.of("C:/futuremediamainwebsite/frontend/future_main_web_final/src/data/sponsorship-offers.json")
        );
        for (Path option : options) {
            if (Files.isRegularFile(option)) return option;
        }
        return null;
    }
}
