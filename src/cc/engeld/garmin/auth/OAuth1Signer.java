package cc.engeld.garmin.auth;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Builds an OAuth 1.0a "Authorization" header (HMAC-SHA1), following RFC 5849.
 *
 * Garmin Connect's unofficial API uses OAuth1 to exchange the SSO login
 * ticket for an OAuth1 token, and OAuth1 again to exchange that token for
 * the OAuth2 bearer token actually used against connectapi.garmin.com.
 */
final class OAuth1Signer {

    private static final SecureRandom RANDOM = new SecureRandom();

    private OAuth1Signer() {
    }

    static String authorizationHeader(String method,
                                       String url,
                                       String consumerKey,
                                       String consumerSecret,
                                       String token,
                                       String tokenSecret,
                                       Map<String, String> extraParams) {
        Map<String, String> oauthParams = new TreeMap<>();
        oauthParams.put("oauth_consumer_key", consumerKey);
        oauthParams.put("oauth_nonce", nonce());
        oauthParams.put("oauth_signature_method", "HMAC-SHA1");
        oauthParams.put("oauth_timestamp", String.valueOf(System.currentTimeMillis() / 1000));
        oauthParams.put("oauth_version", "1.0");
        if (token != null && !token.isEmpty()) {
            oauthParams.put("oauth_token", token);
        }

        Map<String, String> allParams = new TreeMap<>(oauthParams);
        if (extraParams != null) {
            allParams.putAll(extraParams);
        }

        String signature = sign(method, url, allParams, consumerSecret, tokenSecret);
        oauthParams.put("oauth_signature", signature);

        StringBuilder header = new StringBuilder("OAuth ");
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, String> entry : oauthParams.entrySet()) {
            parts.add(percentEncode(entry.getKey()) + "=\"" + percentEncode(entry.getValue()) + "\"");
        }
        header.append(String.join(", ", parts));
        return header.toString();
    }

    private static String sign(String method, String url, Map<String, String> allParams,
                                String consumerSecret, String tokenSecret) {
        String baseUrl = baseUrl(url);
        String normalizedParams = normalizeParams(allParams);
        String baseString = percentEncode(method.toUpperCase()) + "&" + percentEncode(baseUrl)
                + "&" + percentEncode(normalizedParams);
        String signingKey = percentEncode(consumerSecret) + "&" + percentEncode(tokenSecret == null ? "" : tokenSecret);

        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(signingKey.getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
            byte[] rawSignature = mac.doFinal(baseString.getBytes(StandardCharsets.UTF_8));
            return java.util.Base64.getEncoder().encodeToString(rawSignature);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to compute OAuth1 signature", e);
        }
    }

    private static String baseUrl(String url) {
        URI uri = URI.create(url);
        return uri.getScheme() + "://" + uri.getHost()
                + (uri.getPort() > 0 && uri.getPort() != 443 && uri.getPort() != 80 ? ":" + uri.getPort() : "")
                + uri.getPath();
    }

    private static String normalizeParams(Map<String, String> params) {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, String> entry : new TreeMap<>(params).entrySet()) {
            parts.add(percentEncode(entry.getKey()) + "=" + percentEncode(entry.getValue()));
        }
        return String.join("&", parts);
    }

    static String percentEncode(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            char c = (char) (b & 0xff);
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9')
                    || c == '-' || c == '.' || c == '_' || c == '~') {
                sb.append(c);
            } else {
                sb.append('%').append(String.format("%02X", b & 0xff));
            }
        }
        return sb.toString();
    }

    private static String nonce() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }
}
