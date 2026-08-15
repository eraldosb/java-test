package cc.engeld.garmin.model;

import java.util.Map;

/**
 * Lookup tables for the numeric ids Garmin Connect's (undocumented, internal)
 * workout-service API expects.
 *
 * <p><b>These values are reverse-engineered</b> from community projects that
 * inspected real requests made by the Garmin Connect web app; Garmin
 * publishes no official schema for them. The entries below (running/cycling,
 * the step types, and time/distance/lap-button end conditions) are the ones
 * consistently reported across those projects and are safe to rely on. For
 * anything else, pass an explicit {@code {"id": ..., "key": "..."}} pair in
 * the workout JSON instead of a bare sport/target name, and verify it by
 * creating a similar workout by hand on connect.garmin.com and inspecting
 * the POST to {@code /workout-service/workout} in your browser's network
 * tab, since Garmin can renumber these without notice.
 */
public final class GarminIds {

    private GarminIds() {
    }

    public static final Map<String, TypeRef> SPORTS = Map.of(
            "running", new TypeRef(1, "running"),
            "cycling", new TypeRef(2, "cycling")
    );

    public static final Map<String, TypeRef> STEP_TYPES = Map.of(
            "warmup", new TypeRef(1, "warmup"),
            "cooldown", new TypeRef(2, "cooldown"),
            "interval", new TypeRef(3, "interval"),
            "recovery", new TypeRef(4, "recovery"),
            "rest", new TypeRef(5, "rest"),
            "repeat", new TypeRef(6, "repeat"),
            "other", new TypeRef(7, "other")
    );

    public static final Map<String, TypeRef> END_CONDITIONS = Map.of(
            "lap_button", new TypeRef(1, "lap.button"),
            "time", new TypeRef(2, "time"),
            "distance", new TypeRef(3, "distance"),
            "iterations", new TypeRef(7, "iterations")
    );

    public static final TypeRef NO_TARGET = new TypeRef(1, "no.target");

    /**
     * Target types beyond "no target" (pace/heart-rate/cadence/power zones)
     * are reported less consistently across community references than the
     * sport/step-type/end-condition tables above. Treat these as a
     * best-effort starting point and double-check against a real request if
     * a pace- or heart-rate-targeted step does not import as expected.
     */
    public static final Map<String, TypeRef> TARGET_TYPES = Map.of(
            "no_target", NO_TARGET,
            "pace_zone", new TypeRef(6, "pace.zone"),
            "heart_rate_zone", new TypeRef(4, "heart.rate.zone"),
            "cadence_zone", new TypeRef(3, "cadence.zone"),
            "power_zone", new TypeRef(2, "power.zone")
    );

    public static TypeRef targetType(String name) {
        TypeRef ref = TARGET_TYPES.get(name);
        if (ref == null) {
            throw new IllegalArgumentException("Unknown target type '" + name + "'. Known: " + TARGET_TYPES.keySet());
        }
        return ref;
    }

    public static TypeRef sport(String name) {
        TypeRef ref = SPORTS.get(name);
        if (ref == null) {
            throw new IllegalArgumentException(
                    "Unknown sport '" + name + "'. Known: " + SPORTS.keySet()
                            + ". For anything else, set \"sport\": {\"id\": N, \"key\": \"...\"} explicitly "
                            + "(see class GarminIds for how to find the right values).");
        }
        return ref;
    }

    public static TypeRef stepType(String name) {
        TypeRef ref = STEP_TYPES.get(name);
        if (ref == null) {
            throw new IllegalArgumentException("Unknown step type '" + name + "'. Known: " + STEP_TYPES.keySet());
        }
        return ref;
    }

    public static TypeRef endCondition(String name) {
        TypeRef ref = END_CONDITIONS.get(name);
        if (ref == null) {
            throw new IllegalArgumentException("Unknown end condition '" + name + "'. Known: " + END_CONDITIONS.keySet());
        }
        return ref;
    }
}
