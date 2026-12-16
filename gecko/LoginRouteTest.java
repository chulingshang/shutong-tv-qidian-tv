package cn.shutong.tvreader;

public class LoginRouteTest {
    static void expect(String expected, String input) {
        if (!expected.equals(LoginRoute.classify(input))) throw new AssertionError(expected);
    }
    public static void main(String[] args) {
        if (!"yes".equals(LoginRoute.mergeAccountState("yes", "unknown"))) throw new AssertionError("unknown must retain confirmed login");
        if (!"no".equals(LoginRoute.mergeAccountState("no", "unknown"))) throw new AssertionError("unknown must retain confirmed logout");
        if (!"yes".equals(LoginRoute.mergeAccountState("unknown", "yes"))) throw new AssertionError("confirmed login must be accepted");
        if (!"no".equals(LoginRoute.mergeAccountState("yes", "no"))) throw new AssertionError("confirmed logout must replace login");
        if (!"verify".equals(LoginRoute.mergeAccountState("yes", "verify"))) throw new AssertionError("verification must remain visible");
        if (!"unknown".equals(LoginRoute.mergeAccountState("", "unknown"))) throw new AssertionError("initial inconclusive probe remains unknown");
        if(!LoginRoute.shelf("https://my.qidian.com/bookcase/") || !LoginRoute.shelf("https://my.qidian.com/bookcase?page=2"))throw new AssertionError();
        for(String u:new String[]{null,"https://my.qidian.com/","https://my.qidian.com/bookcaseFake","http://my.qidian.com/bookcase/","https://my.qidian.com@other.org/bookcase/","https://my.qidian.com/bookcase/../account"})if(LoginRoute.shelf(u))throw new AssertionError();
        expect("passport", "https://passport.qidian.com/login.html");
        if (!LoginRoute.loginPage("https://passport.qidian.com/login.html?returnUrl=ignored")) throw new AssertionError("explicit login page");
        for (String u : new String[]{null,"https://passport.qidian.com/autoLogin","https://ptlogin.qidian.com/login.html","https://passport.qidian.com/login.html/fake","https://passport.qidian.com.example.org/login.html","http://passport.qidian.com/login.html"})
            if (LoginRoute.loginPage(u)) throw new AssertionError("handoff is not proof of logout");
        expect("handoff", "https://ptlogin.qidian.com/next?returnUrl=https%3A%2F%2Fwww.qidian.com%2F");
        expect("handoff", "https://ptlogin.yuewen.com:443/");
        expect("site", "https://www.qidian.com/");
        expect("account", "https://my.qidian.com/bookcase/");
        expect("verification", "https://aq.yuewen.com/");
        for (String url : new String[]{null,"","http://ptlogin.qidian.com/","https://ptlogin.qidian.com.example.org/",
            "https://example.org@ptlogin.qidian.com/","https://www.qidian.com@example.org/","https://ptlogin.qidian.com:8080/",
            "https://example.org\\@ptlogin.qidian.com/","intent://example.org/","https://example.org/?next=https://www.qidian.com/"}) expect("blocked",url);
        System.out.println("LoginRoute: official callbacks and negative cases passed");
    }
}
