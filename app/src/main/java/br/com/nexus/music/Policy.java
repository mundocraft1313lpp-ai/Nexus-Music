package br.com.nexus.music;
import java.net.URI;
import java.util.Locale;
import java.util.regex.Pattern;
final class Policy {
    static boolean https(String value) {
        try { URI u = URI.create(value); return "https".equalsIgnoreCase(u.getScheme()) && u.getHost()!=null && u.getUserInfo()==null; } catch(Exception e){return false;}
    }
    static boolean commonsAudio(String value) {
        try { return https(value) && "upload.wikimedia.org".equalsIgnoreCase(URI.create(value).getHost()); } catch(Exception e){return false;}
    }
    static boolean commonsLicense(String label) {
        String x=label.trim().toLowerCase(Locale.ROOT);
        return x.equals("public domain") || x.equals("cc0") || x.equals("cc0 1.0") || Pattern.matches("cc by(-sa)? [1-4]\\.[05]( [a-z]+)?",x);
    }
    static boolean jamendoDownload(boolean allowed, String url, String license) {
        return allowed && https(url) && license!=null && (license.startsWith("https://creativecommons.org/licenses/") || license.startsWith("http://creativecommons.org/licenses/"));
    }
    static boolean audiusId(String value){return value!=null&&value.matches("[A-Za-z0-9]{3,64}");}
    static boolean audiusDownload(boolean allowed,boolean conditions,boolean gated,boolean unlisted){return allowed&&!conditions&&!gated&&!unlisted;}
}
