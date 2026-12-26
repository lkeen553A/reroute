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

        String tg = "https://t.me/reroute_app";
        require(tg.equals(AuthorSupportLink.verifiedTelegramChannel(" " + tg + " ")), "Public Telegram channel");
        for (String invalidTg : new String[] {
                null, "", "http://t.me/reroute_app", "https://t.me/", "https://t.me/abc",
                "https://t.me/reroute_app?start=1", "https://t.me/reroute_app/123",
                "https://t.me.evil.example/reroute_app", "javascript:alert(1)"
        }) {
            require(AuthorSupportLink.verifiedTelegramChannel(invalidTg).isEmpty(), "Unsafe Telegram URL accepted: " + invalidTg);
        }

        String fdroid = "https://lkeen553a.github.io/reroute/";
        String gh = "https://github.com/lkeen553A/reroute";
        require(fdroid.equals(AuthorSupportLink.verifiedProjectPage(fdroid)), "Official F-Droid landing URL");
        require(gh.equals(AuthorSupportLink.verifiedProjectPage(gh)), "Official GitHub repo URL");
        for (String invalidProj : new String[] {
                null, "", "http://lkeen553a.github.io/reroute/", "https://lkeen553a.github.io/other/",
                "https://github.com/other/reroute", fdroid + "?ref=1", "https://evil.example/reroute/"
        }) {
            require(AuthorSupportLink.verifiedProjectPage(invalidProj).isEmpty(), "Unsafe project URL accepted: " + invalidProj);
        }
        System.out.println("AuthorSupportLinkTest passed");
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
