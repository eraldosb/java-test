package cc.engeld.garmin.auth;

import cc.engeld.garmin.json.Json;
import java.io.IOException;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Logs in to Garmin Connect using the same unofficial SSO + OAuth1/OAuth2
 * flow used by community projects such as garth and python-garminconnect
 * (Garmin does not offer a self-service public API for personal use).
 *
 * <p>Flow: (1) load the SSO sign-in form to obtain a CSRF token and session
 * cookies, (2) POST username/password to get a service ticket, (3) exchange
 * the ticket for an OAuth1 token, (4) exchange the OAuth1 token for the
 * OAuth2 bearer token used by every connectapi.garmin.com call.
 *
 * <p>This is unofficial and reverse-engineered: Garmin can change it at any
 * time, and multi-factor authentication is not supported by this simple
 * client. Use only for accessing your own account.
 */
public final class GarminAuthenticator {

    private static final String SSO_HOST = "https://sso.garmin.com";
    private static final String CONNECT_API_HOST = "https://connectapi.garmin.com";
    private static final String SIGNIN_URL = SSO_HOST + "/sso/signin";
    private static final String OAUTH_CONSUMER_URL = "https://thegarth.s3.amazonaws.com/oauth_consumer.json";
    private static final String USER_AGENT = "com.garmin.android.apps.connectmobile";

    private final HttpClient httpClient;

    public GarminAuthenticator() {
        this.httpClient = HttpClient.newBuilder()
                .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    public static final class AuthenticationException extends RuntimeException {
        public AuthenticationException(String message) {
            super(message);
        }
    }

    /** Logs in with username/password and returns fresh tokens ready to persist. */
    public GarminTokens login(String username, String password) {
        try {
            GarminTokens tokens = new GarminTokens();
            fetchConsumerCredentials(tokens);

            Map<String, String> signinParams = signinParams();
            String signinUrl = SIGNIN_URL + "?" + toQueryString(signinParams);

            String csrfToken = fetchCsrfToken(signinUrl);
            String ticket = submitCredentials(signinUrl, username, password, csrfToken);

            exchangeTicketForOAuth1(ticket, tokens);
            exchangeOAuth1ForOAuth2(tokens);
            return tokens;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new AuthenticationException("Garmin Connect login failed: " + e.getMessage());
        }
    }

    /**
     * Re-derives a fresh OAuth2 bearer token from the (long-lived) OAuth1
     * token already stored, without asking for the password again.
     */
    public void refresh(GarminTokens tokens) {
        if (tokens.oauth1Token == null || tokens.oauth1TokenSecret == null) {
            throw new AuthenticationException("No stored Garmin session; run login again.");
        }
        try {
            if (tokens.consumerKey == null || tokens.consumerSecret == null) {
                fetchConsumerCredentials(tokens);
            }
            exchangeOAuth1ForOAuth2(tokens);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new AuthenticationException("Garmin Connect token refresh failed: " + e.getMessage());
        }
    }

    private void fetchConsumerCredentials(GarminTokens tokens) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(OAUTH_CONSUMER_URL))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new AuthenticationException(
                    "Could not fetch Garmin OAuth consumer credentials (HTTP " + response.statusCode() + ")");
        }
        Map<String, Object> data = Json.parseObject(response.body());
        tokens.consumerKey = (String) data.get("consumer_key");
        tokens.consumerSecret = (String) data.get("consumer_secret");
    }

    private Map<String, String> signinParams() {
        Map<String, String> params = new LinkedHashMap<>();
        params.put("id", "gauth-widget");
        params.put("embedWidget", "true");
        params.put("gauthHost", SSO_HOST + "/sso/embed");
        params.put("service", SSO_HOST + "/sso/embed");
        params.put("source", SSO_HOST + "/sso/embed");
        params.put("redirectAfterAccountLoginUrl", SSO_HOST + "/sso/embed");
        params.put("redirectAfterAccountCreationUrl", SSO_HOST + "/sso/embed");
        params.put("locale", "en_US");
        params.put("clientId", "GarminConnect");
        params.put("consumeServiceTicket", "false");
        params.put("generateExtraServiceTicket", "true");
        params.put("generateTwoExtraServiceTickets", "true");
        params.put("generateNoServiceTicket", "false");
        return params;
    }

    private String fetchCsrfToken(String signinUrl) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(signinUrl))
                .header("User-Agent", USER_AGENT)
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        Matcher matcher = Pattern.compile("name=\"_csrf\"\\s+value=\"(.*?)\"").matcher(response.body());
        if (!matcher.find()) {
            throw new AuthenticationException("Could not find CSRF token on Garmin sign-in page.");
        }
        return matcher.group(1);
    }

    private String submitCredentials(String signinUrl, String username, String password, String csrfToken)
            throws IOException, InterruptedException {
        String form = "username=" + encode(username)
                + "&password=" + encode(password)
                + "&embed=" + encode("true")
                + "&_csrf=" + encode(csrfToken);

        HttpRequest request = HttpRequest.newBuilder(URI.create(signinUrl))
                .header("User-Agent", USER_AGENT)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Referer", signinUrl)
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        String body = response.body();

        if (body.contains("id=\"j_id0:javax.faces.resource")) {
            // Unexpected page; fall through to the generic checks below.
        }
        if (Pattern.compile("(?i)invalid.*(username|password)").matcher(body).find()) {
            throw new AuthenticationException("Invalid Garmin Connect username or password.");
        }
        if (body.contains("verifyMFA") || body.contains("sendMFAForm") || body.toLowerCase().contains("multi-factor")) {
            throw new AuthenticationException(
                    "This Garmin account requires multi-factor authentication, which this simple CLI does not support. "
                            + "Disable MFA or generate an app-specific session another way.");
        }

        Matcher matcher = Pattern.compile("response_url\\s*=\\s*'(.*?)'").matcher(body);
        if (!matcher.find()) {
            throw new AuthenticationException("Garmin sign-in did not return a service ticket; login likely failed.");
        }
        String responseUrl = matcher.group(1).replace("\\/", "/");
        Matcher ticketMatcher = Pattern.compile("ticket=([^&\"']+)").matcher(responseUrl);
        if (!ticketMatcher.find()) {
            throw new AuthenticationException("Could not extract service ticket from Garmin sign-in response.");
        }
        return ticketMatcher.group(1);
    }

    private void exchangeTicketForOAuth1(String ticket, GarminTokens tokens) throws IOException, InterruptedException {
        String url = CONNECT_API_HOST + "/oauth-service/oauth/preauthorized";
        Map<String, String> params = new TreeMap<>();
        params.put("ticket", ticket);
        params.put("login-url", SSO_HOST + "/sso/embed");
        params.put("accepts-mfa-tokens", "true");

        String fullUrl = url + "?" + toQueryString(params);
        String authHeader = OAuth1Signer.authorizationHeader(
                "GET", url, tokens.consumerKey, tokens.consumerSecret, null, null, params);

        HttpRequest request = HttpRequest.newBuilder(URI.create(fullUrl))
                .header("User-Agent", USER_AGENT)
                .header("Authorization", authHeader)
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new AuthenticationException(
                    "Could not exchange Garmin service ticket for an OAuth1 token (HTTP " + response.statusCode() + ")");
        }
        Map<String, String> parsed = parseFormEncoded(response.body());
        tokens.oauth1Token = parsed.get("oauth_token");
        tokens.oauth1TokenSecret = parsed.get("oauth_token_secret");
        if (tokens.oauth1Token == null || tokens.oauth1TokenSecret == null) {
            throw new AuthenticationException("Garmin OAuth1 exchange response was missing token fields.");
        }
    }

    private void exchangeOAuth1ForOAuth2(GarminTokens tokens) throws IOException, InterruptedException {
        String url = CONNECT_API_HOST + "/oauth-service/oauth/exchange/user/2.0";
        String authHeader = OAuth1Signer.authorizationHeader(
                "POST", url, tokens.consumerKey, tokens.consumerSecret,
                tokens.oauth1Token, tokens.oauth1TokenSecret, Map.of());

        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .header("Authorization", authHeader)
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(""))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new AuthenticationException(
                    "Could not exchange Garmin OAuth1 token for an OAuth2 access token (HTTP "
                            + response.statusCode() + "): " + response.body());
        }
        Map<String, Object> data = Json.parseObject(response.body());
        tokens.oauth2AccessToken = (String) data.get("access_token");
        tokens.oauth2RefreshToken = (String) data.get("refresh_token");
        Number expiresIn = (Number) data.getOrDefault("expires_in", 3300);
        tokens.oauth2ExpiresAtEpochSeconds = System.currentTimeMillis() / 1000 + expiresIn.longValue();
    }

    private static Map<String, String> parseFormEncoded(String body) {
        Map<String, String> result = new LinkedHashMap<>();
        for (String pair : body.split("&")) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                result.put(decode(kv[0]), decode(kv[1]));
            }
        }
        return result;
    }

    private static String toQueryString(Map<String, String> params) {
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> entry : params.entrySet()) {
            if (sb.length() > 0) {
                sb.append('&');
            }
            sb.append(encode(entry.getKey())).append('=').append(encode(entry.getValue()));
        }
        return sb.toString();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String decode(String value) {
        return java.net.URLDecoder.decode(value, StandardCharsets.UTF_8);
    }
}
