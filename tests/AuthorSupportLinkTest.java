package dev.reroute.app;

public final class AuthorSupportLinkTest {
    public static void main(String[] args) {
        String donation = "https://www.donationalerts.com/r/reroute_app";
        require(donation.equals(AuthorSupportLink.verifiedDonationAlerts("  " + donation + "  ")), "Public DonationAlerts recipient");
        require((donation + "/").equals(AuthorSupportLink.verifiedDonationAlerts(donation + "/")), "Trailing slash");
        for (String invalid : new String[] {
                null, "", "  ",
                "http://www.donationalerts.com/r/reroute_app",
                "https://www.donationalerts.com/",
                "https://www.donationalerts.com/r/",
                "https://www.donationalerts.com.evil.example/r/reroute_app",
                "https://www.donationalerts.com@evil.example/r/reroute_app",
                "https://user@www.donationalerts.com/r/reroute_app",
                "https://www.donationalerts.com:443/r/reroute_app",
                "https://www.donationalerts.com/r/%72eroute_app",
                "https://www.donationalerts.com/r/../login",
                donation + "?device=123",
                donation + "#id",
                donation + "/pay",
                "javascript:alert(1)",
                "not a URL"
        }) {
            require(AuthorSupportLink.verifiedDonationAlerts(invalid).isEmpty(), "Unsafe or unexpected URL accepted: " + invalid);
        }
        System.out.println("AuthorSupportLinkTest passed");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
