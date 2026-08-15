package cc.engeld.garmin.cli;

import cc.engeld.garmin.GarminConnectClient;
import cc.engeld.garmin.auth.GarminAuthenticator;
import cc.engeld.garmin.auth.GarminTokens;
import cc.engeld.garmin.model.Workout;
import cc.engeld.garmin.workout.WorkoutParser;
import java.io.Console;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

/**
 * Command-line entry point for the Garmin Connect connector.
 *
 * <pre>
 *   java -jar garmin-connect.jar login
 *   java -jar garmin-connect.jar activities [limit]
 *   java -jar garmin-connect.jar upload-workout path/to/workout.json
 *   java -jar garmin-connect.jar whoami
 * </pre>
 */
public final class GarminCli {

    public static void main(String[] args) {
        if (args.length == 0) {
            printUsage();
            System.exit(1);
        }

        String command = args[0];
        try {
            switch (command) {
                case "login" -> login();
                case "activities" -> activities(args.length > 1 ? Integer.parseInt(args[1]) : 10);
                case "upload-workout" -> {
                    if (args.length < 2) {
                        System.err.println("Usage: upload-workout <workout.json>");
                        System.exit(1);
                    }
                    uploadWorkout(args[1]);
                }
                case "whoami" -> whoami();
                default -> {
                    printUsage();
                    System.exit(1);
                }
            }
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            System.exit(1);
        }
    }

    private static void printUsage() {
        System.out.println("""
                Garmin Connect connector

                Usage:
                  login                              Log in with your Garmin Connect username/password and store a session
                  activities [limit]                 List your most recent activities (default 10)
                  upload-workout <workout.json>       Upload a workout (e.g. one created in a Claude chat) to Garmin Connect
                  whoami                              Show the profile of the currently logged-in account
                """);
    }

    private static void login() throws IOException {
        Console console = System.console();
        String username;
        String password;
        if (console != null) {
            username = console.readLine("Garmin Connect e-mail/username: ");
            char[] passwordChars = console.readPassword("Garmin Connect password: ");
            password = new String(passwordChars);
        } else {
            // Fallback for environments without an interactive console (e.g. piping input).
            username = System.getenv("GARMIN_USERNAME");
            password = System.getenv("GARMIN_PASSWORD");
            if (username == null || password == null) {
                System.err.println("No interactive console available; set GARMIN_USERNAME and GARMIN_PASSWORD instead.");
                System.exit(1);
                return;
            }
        }

        GarminAuthenticator authenticator = new GarminAuthenticator();
        GarminTokens tokens = authenticator.login(username, password);
        Path storePath = GarminTokens.defaultStorePath();
        tokens.saveTo(storePath);
        System.out.println("Login successful. Session stored at " + storePath);
    }

    private static GarminConnectClient buildClient() {
        Path storePath = GarminTokens.defaultStorePath();
        GarminTokens tokens = GarminTokens.loadFrom(storePath);
        if (tokens == null) {
            throw new IllegalStateException("No stored session found. Run \"login\" first.");
        }
        return new GarminConnectClient(tokens, storePath);
    }

    private static void activities(int limit) {
        GarminConnectClient client = buildClient();
        List<Object> activities = client.listActivities(limit);
        if (activities.isEmpty()) {
            System.out.println("No activities found.");
            return;
        }
        for (Object item : activities) {
            @SuppressWarnings("unchecked")
            Map<String, Object> activity = (Map<String, Object>) item;
            System.out.printf("%-10s  %-20s  %s%n",
                    activity.getOrDefault("activityId", ""),
                    activity.getOrDefault("startTimeLocal", ""),
                    activity.getOrDefault("activityName", ""));
        }
    }

    private static void uploadWorkout(String path) throws IOException {
        String json = Files.readString(Path.of(path), StandardCharsets.UTF_8);
        Workout workout = WorkoutParser.parse(json);
        GarminConnectClient client = buildClient();
        long workoutId = client.createWorkout(workout);
        System.out.println("Workout \"" + workout.name + "\" created with id " + workoutId);
        System.out.println("View it at: https://connect.garmin.com/modern/workout/" + workoutId);
    }

    private static void whoami() {
        GarminConnectClient client = buildClient();
        Map<String, Object> profile = client.getUserProfile();
        System.out.println("Logged in as: " + profile.getOrDefault("displayName", profile));
    }
}
