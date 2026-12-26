package dev.reroute.app;

import java.net.URI;
import java.net.URISyntaxException;

/** Validates public DonationAlerts, Telegram channel, and project URLs only. Never appends device or tracking parameters. */
final class AuthorSupportLink {
    private AuthorSupportLink() {}

    static String verifiedDonationAlerts(String value) {
        if (value == null) return "";
        try {
            URI uri = new URI(value.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !"www.donationalerts.com".equalsIgnoreCase(uri.getRawAuthority())
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || uri.getRawPath() == null
                    || !uri.getRawPath().matches("/r/[A-Za-z0-9_.-]+/?")) {
                return "";
            }
            return uri.toASCIIString();
        } catch (URISyntaxException ignored) {
            return "";
        }
    }

    static String verifiedTelegramChannel(String value) {
        if (value == null) return "";
        try {
            URI uri = new URI(value.trim());
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !"t.me".equalsIgnoreCase(uri.getRawAuthority())
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || uri.getRawPath() == null
                    || !uri.getRawPath().matches("/[A-Za-z][A-Za-z0-9_]{4,31}/?")) {
                return "";
            }
            return uri.toASCIIString();
        } catch (URISyntaxException ignored) {
            return "";
        }
    }

    static String verifiedProjectPage(String value) {
        if (value == null) return "";
        try {
            URI uri = new URI(value.trim());
            String host = uri.getRawAuthority();
            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || host == null
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || uri.getRawPath() == null) {
                return "";
            }
            String path = uri.getRawPath();
            if ("lkeen553a.github.io".equalsIgnoreCase(host) && "/reroute/".equals(path)) {
                return uri.toASCIIString();
            }
            if ("github.com".equalsIgnoreCase(host) && path.matches("/lkeen553A/reroute/?")) {
                return uri.toASCIIString();
            }
            return "";
        } catch (URISyntaxException ignored) {
            return "";
        }
    }
}
