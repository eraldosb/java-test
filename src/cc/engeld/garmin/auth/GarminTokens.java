package cc.engeld.garmin.auth;

import cc.engeld.garmin.json.Json;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * Holds the credentials needed to call the Garmin Connect API and persists
 * them to a local file so the user does not have to log in on every run.
 *
 * The OAuth1 token/secret are long-lived (they represent the SSO session);
 * the OAuth2 access token is short-lived (about an hour) and is re-derived
 * from the OAuth1 token when it expires, without a fresh username/password
 * login. See {@link GarminAuthenticator#refresh(GarminTokens)}.
 */
public final class GarminTokens {

    public String consumerKey;
    public String consumerSecret;

    public String oauth1Token;
    public String oauth1TokenSecret;

    public String oauth2AccessToken;
    public String oauth2RefreshToken;
    public long oauth2ExpiresAtEpochSeconds;

    public boolean isAccessTokenValid() {
        return oauth2AccessToken != null
                && System.currentTimeMillis() / 1000 < oauth2ExpiresAtEpochSeconds - 30;
    }

    public static Path defaultStorePath() {
        String home = System.getProperty("user.home");
        return Path.of(home, ".garmin-connect", "tokens.json");
    }

    public static GarminTokens loadFrom(Path path) {
        if (!Files.exists(path)) {
            return null;
        }
        try {
            String content = Files.readString(path, StandardCharsets.UTF_8);
            Map<String, Object> data = Json.parseObject(content);
            GarminTokens tokens = new GarminTokens();
            tokens.consumerKey = (String) data.get("consumerKey");
            tokens.consumerSecret = (String) data.get("consumerSecret");
            tokens.oauth1Token = (String) data.get("oauth1Token");
            tokens.oauth1TokenSecret = (String) data.get("oauth1TokenSecret");
            tokens.oauth2AccessToken = (String) data.get("oauth2AccessToken");
            tokens.oauth2RefreshToken = (String) data.get("oauth2RefreshToken");
            Object expiresAt = data.get("oauth2ExpiresAtEpochSeconds");
            tokens.oauth2ExpiresAtEpochSeconds = expiresAt == null ? 0 : ((Number) expiresAt).longValue();
            return tokens;
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read token store at " + path, e);
        }
    }

    public void saveTo(Path path) {
        try {
            Files.createDirectories(path.getParent());
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("consumerKey", consumerKey);
            data.put("consumerSecret", consumerSecret);
            data.put("oauth1Token", oauth1Token);
            data.put("oauth1TokenSecret", oauth1TokenSecret);
            data.put("oauth2AccessToken", oauth2AccessToken);
            data.put("oauth2RefreshToken", oauth2RefreshToken);
            data.put("oauth2ExpiresAtEpochSeconds", oauth2ExpiresAtEpochSeconds);
            Files.writeString(path, Json.write(data), StandardCharsets.UTF_8);
            restrictPermissions(path);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write token store at " + path, e);
        }
    }

    private static void restrictPermissions(Path path) {
        try {
            Set<PosixFilePermission> perms = PosixFilePermissions.fromString("rw-------");
            Files.setPosixFilePermissions(path, perms);
        } catch (UnsupportedOperationException | IOException ignored) {
            // Not a POSIX filesystem (e.g. Windows); nothing we can do about permissions there.
        }
    }
}
