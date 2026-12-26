package dev.reroute.app;

import java.net.URI;
import java.net.URISyntaxException;

/** Validates public DonationAlerts support URLs only. Never appends device or tracking parameters. */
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
}
