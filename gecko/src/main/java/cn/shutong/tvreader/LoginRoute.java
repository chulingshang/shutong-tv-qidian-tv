package cn.shutong.tvreader;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

// Auth navigation only. Never log the URL or any part provided by a remote page.
final class LoginRoute {
    // An inconclusive page probe is not evidence that a confirmed session ended.
    static String mergeAccountState(String previous, String observed) {
        if ("yes".equals(observed) || "no".equals(observed) || "verify".equals(observed)) return observed;
        if ("yes".equals(previous) || "no".equals(previous)) return previous;
        return "unknown";
    }

    static boolean loginPage(String url) {
        if (!"passport".equals(classify(url))) return false;
        try {
            return "/login.html".equals(new URI(url).getRawPath());
        } catch (URISyntaxException ignored) { return false; }
    }

    static boolean shelf(String url) {
        if (url == null || url.indexOf('\\') >= 0) return false;
        try {
            URI u = new URI(url);
            return "https".equals(u.getScheme()) && "my.qidian.com".equals(u.getRawAuthority())
                && u.getRawPath().matches("/bookcase/?");
        } catch (URISyntaxException ignored) { return false; }
    }
    static String classify(String url) {
        if (url == null || url.indexOf('\\') >= 0) return "blocked";
        try {
            URI u = new URI(url);
            if (!"https".equalsIgnoreCase(u.getScheme()) || u.getRawUserInfo() != null
                    || u.getHost() == null || (u.getPort() != -1 && u.getPort() != 443)) return "blocked";
            switch (u.getHost().toLowerCase(Locale.US)) {
                case "www.qidian.com": return "site";
                case "my.qidian.com": return "account";
                case "passport.qidian.com": case "passport.yuewen.com": return "passport";
                case "ptlogin.qidian.com": case "ptlogin.yuewen.com": return "handoff";
                case "aq.yuewen.com": return "verification";
                case "www.yuewen.com": return "publisher";
                default: return "blocked";
            }
        } catch (URISyntaxException ignored) { return "blocked"; }
    }
}
