package com.futuremedia.config;

import java.util.List;

/**
 * Modules a super admin can assign to a staff account.
 * The admin menu is built from the same keys.
 */
public final class AccessCatalog {

    public record Item(String key, String group, String label) {}

    public static final List<Item> ALL = List.of(
            new Item("home.testimonials", "Home", "Testimonials"),
            new Item("advertise.offers", "Advertise", "Offers"),
            new Item("advertise.enquiries", "Advertise", "Offer enquiries"),
            new Item("conferences.content", "Conferences", "Conference page"),
            new Item("conferences.requests", "Conferences", "Conference forms"),
            new Item("brands.catalog", "Brands", "Brands and offers"),
            new Item("insights.content", "Audience Insights", "Statistics"),
            new Item("insights.audits", "Audience Insights", "Media audits"),
            new Item("news.manage", "Latest News", "News"),
            new Item("gallery.manage", "Company", "Gallery"),
            new Item("vacancies.manage", "Company", "Vacancies"),
            new Item("applications.jobs", "Company", "Job applications"),
            new Item("contacts.inbox", "Company", "Contact messages"),
            new Item("newsletter.manage", "Company", "Newsletter"),
            new Item("leads.manage", "Inbox", "Leads"),
            new Item("documents.manage", "Inbox", "Documents and requests"),
            new Item("applications.freelancers", "Inbox", "Freelancer applications"),
            new Item("shopbeat.manage", "Inbox", "Shopbeat"),
            new Item("events.manage", "Studio", "Events"),
            new Item("banners.manage", "Studio", "Banners"),
            new Item("freelancers.manage", "Studio", "Freelancer roles"),
            new Item("email.manage", "Studio", "Email"),
            new Item("catalog.manage", "Studio", "Sales, services and sources")
    );

    public static boolean known(String key) {
        return ALL.stream().anyMatch(item -> item.key().equals(key));
    }

    private AccessCatalog() {}
}
