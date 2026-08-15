package cc.engeld.garmin;

import cc.engeld.garmin.auth.GarminAuthenticator;
import cc.engeld.garmin.auth.GarminTokens;
import cc.engeld.garmin.json.Json;
import cc.engeld.garmin.model.Workout;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Talks to the Garmin Connect API (connectapi.garmin.com) using an OAuth2
 * bearer token, refreshing it automatically when it expires.
 */
public final class GarminConnectClient {

    private static final String API_HOST = "https://connectapi.garmin.com";
    private static final String USER_AGENT = "com.garmin.android.apps.connectmobile";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private final GarminAuthenticator authenticator = new GarminAuthenticator();
    private final Path tokenStorePath;
    private GarminTokens tokens;

    public GarminConnectClient(GarminTokens tokens, Path tokenStorePath) {
        this.tokens = tokens;
        this.tokenStorePath = tokenStorePath;
    }

    public static class GarminApiException extends RuntimeException {
        public final int statusCode;

        public GarminApiException(int statusCode, String message) {
            super(message);
            this.statusCode = statusCode;
        }
    }

    /** Returns the authenticated user's basic profile (id, display name, ...). */
    public Map<String, Object> getUserProfile() {
        HttpResponse<String> response = get(API_HOST + "/userprofile-service/socialProfile");
        return Json.parseObject(response.body());
    }

    /** Returns the {@code limit} most recent activities, most recent first. */
    @SuppressWarnings("unchecked")
    public List<Object> listActivities(int limit) {
        String url = API_HOST + "/activitylist-service/activities/search/activities?start=0&limit=" + limit;
        HttpResponse<String> response = get(url);
        Object parsed = Json.parse(response.body());
        if (parsed instanceof List) {
            return (List<Object>) parsed;
        }
        throw new GarminApiException(response.statusCode(), "Unexpected activities response: " + response.body());
    }

    /** Uploads a workout definition, returning the new workout's Garmin id. */
    public long createWorkout(Workout workout) {
        String url = API_HOST + "/workout-service/workout";
        String body = Json.write(workout.toApiPayload());
        HttpResponse<String> response = post(url, body);
        if (response.statusCode() / 100 != 2) {
            throw new GarminApiException(response.statusCode(),
                    "Failed to create workout (HTTP " + response.statusCode() + "): " + response.body());
        }
        Map<String, Object> created = Json.parseObject(response.body());
        Object id = created.get("workoutId");
        if (!(id instanceof Number)) {
            throw new GarminApiException(response.statusCode(), "Workout created but response had no workoutId: " + response.body());
        }
        return ((Number) id).longValue();
    }

    private HttpResponse<String> get(String url) {
        ensureFreshToken();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .header("Authorization", "Bearer " + tokens.oauth2AccessToken)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401) {
                throw new GarminApiException(401, "Garmin rejected the access token; try logging in again.");
            }
            if (response.statusCode() / 100 != 2) {
                throw new GarminApiException(response.statusCode(),
                        "Garmin API request failed (HTTP " + response.statusCode() + "): " + response.body());
            }
            return response;
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new GarminApiException(-1, "Network error calling Garmin Connect: " + e.getMessage());
        }
    }

    private HttpResponse<String> post(String url, String jsonBody) {
        ensureFreshToken();
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .header("Authorization", "Bearer " + tokens.oauth2AccessToken)
                    .header("Content-Type", "application/json;charset=UTF-8")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonBody))
                    .build();
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new GarminApiException(-1, "Network error calling Garmin Connect: " + e.getMessage());
        }
    }

    private void ensureFreshToken() {
        if (!tokens.isAccessTokenValid()) {
            authenticator.refresh(tokens);
            tokens.saveTo(tokenStorePath);
        }
    }
}
