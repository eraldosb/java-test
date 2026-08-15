package cc.engeld.garmin.workout;

import cc.engeld.garmin.json.Json;
import cc.engeld.garmin.model.GarminIds;
import cc.engeld.garmin.model.TypeRef;
import cc.engeld.garmin.model.Workout;
import cc.engeld.garmin.model.WorkoutStep;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Parses the simplified workout JSON format (meant to be produced by a
 * Claude chat and saved to a file) into a {@link Workout} ready to upload.
 *
 * <p>Example:
 * <pre>{@code
 * {
 *   "name": "Treino intervalado 5x1km",
 *   "sport": "running",
 *   "steps": [
 *     {"type": "warmup", "durationSec": 600},
 *     {"type": "repeat", "repeatCount": 5, "steps": [
 *       {"type": "interval", "durationSec": 240, "target": "pace_zone", "paceMinPerKm": "4:30", "paceMaxPerKm": "4:15"},
 *       {"type": "recovery", "durationSec": 120}
 *     ]},
 *     {"type": "cooldown", "durationSec": 600}
 *   ]
 * }
 * }</pre>
 *
 * Each step needs either {@code durationSec} (time-based) or
 * {@code distanceMeters} (distance-based). {@code target} defaults to
 * {@code no_target}; see {@link GarminIds#TARGET_TYPES} for the others.
 */
public final class WorkoutParser {

    private WorkoutParser() {
    }

    public static class WorkoutParseException extends RuntimeException {
        public WorkoutParseException(String message) {
            super(message);
        }
    }

    public static Workout parse(String json) {
        Map<String, Object> root = Json.parseObject(json);

        String name = requireString(root, "name");
        TypeRef sport = parseSport(root.get("sport"));

        Object rawSteps = root.get("steps");
        if (!(rawSteps instanceof List)) {
            throw new WorkoutParseException("Workout JSON must have a \"steps\" array.");
        }
        List<WorkoutStep> steps = parseSteps((List<?>) rawSteps);
        if (steps.isEmpty()) {
            throw new WorkoutParseException("Workout must have at least one step.");
        }
        return new Workout(name, sport, steps);
    }

    private static TypeRef parseSport(Object rawSport) {
        if (rawSport instanceof String s) {
            return GarminIds.sport(s);
        }
        if (rawSport instanceof Map<?, ?> map) {
            return explicitTypeRef(map);
        }
        throw new WorkoutParseException(
                "\"sport\" must be a known sport name (e.g. \"running\") or {\"id\":N,\"key\":\"...\"}.");
    }

    private static List<WorkoutStep> parseSteps(List<?> rawSteps) {
        List<WorkoutStep> steps = new ArrayList<>();
        for (Object rawStep : rawSteps) {
            if (!(rawStep instanceof Map)) {
                throw new WorkoutParseException("Each step must be a JSON object.");
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> step = (Map<String, Object>) rawStep;
            steps.add(parseStep(step));
        }
        return steps;
    }

    private static WorkoutStep parseStep(Map<String, Object> step) {
        String type = requireString(step, "type");

        if ("repeat".equals(type)) {
            Object rawRepeatCount = step.get("repeatCount");
            if (!(rawRepeatCount instanceof Number)) {
                throw new WorkoutParseException("A \"repeat\" step needs a numeric \"repeatCount\".");
            }
            Object rawChildren = step.get("steps");
            if (!(rawChildren instanceof List) || ((List<?>) rawChildren).isEmpty()) {
                throw new WorkoutParseException("A \"repeat\" step needs a non-empty nested \"steps\" array.");
            }
            List<WorkoutStep> children = parseSteps((List<?>) rawChildren);
            return WorkoutStep.repeat(((Number) rawRepeatCount).intValue(), children);
        }

        TypeRef stepType = GarminIds.stepType(type);
        TypeRef endCondition;
        double endConditionValue;
        if (step.get("durationSec") instanceof Number durationSec) {
            endCondition = GarminIds.endCondition("time");
            endConditionValue = durationSec.doubleValue();
        } else if (step.get("distanceMeters") instanceof Number distanceMeters) {
            endCondition = GarminIds.endCondition("distance");
            endConditionValue = distanceMeters.doubleValue();
        } else {
            throw new WorkoutParseException(
                    "Step of type \"" + type + "\" needs either \"durationSec\" or \"distanceMeters\".");
        }

        TypeRef targetType = GarminIds.NO_TARGET;
        Double targetLow = null;
        Double targetHigh = null;
        Object rawTarget = step.get("target");
        if (rawTarget instanceof String targetName && !"no_target".equals(targetName)) {
            targetType = GarminIds.targetType(targetName);
            double[] range = targetRange(step, targetName);
            targetLow = range[0];
            targetHigh = range[1];
        } else if (rawTarget instanceof Map<?, ?> map) {
            targetType = explicitTypeRef(map);
            if (map.get("valueLow") instanceof Number low) {
                targetLow = low.doubleValue();
            }
            if (map.get("valueHigh") instanceof Number high) {
                targetHigh = high.doubleValue();
            }
        }

        return WorkoutStep.executable(stepType, endCondition, endConditionValue, targetType, targetLow, targetHigh);
    }

    /** Returns [low, high] in the unit the Garmin API expects for the given target. */
    private static double[] targetRange(Map<String, Object> step, String targetName) {
        if ("pace_zone".equals(targetName)) {
            double speedFast = paceToMetersPerSecond(requireString(step, "paceMinPerKm"));
            double speedSlow = paceToMetersPerSecond(requireString(step, "paceMaxPerKm"));
            return new double[]{Math.min(speedFast, speedSlow), Math.max(speedFast, speedSlow)};
        }
        if ("heart_rate_zone".equals(targetName)) {
            double low = requireNumber(step, "hrMinBpm");
            double high = requireNumber(step, "hrMaxBpm");
            return new double[]{Math.min(low, high), Math.max(low, high)};
        }
        if ("cadence_zone".equals(targetName)) {
            double low = requireNumber(step, "cadenceMinRpm");
            double high = requireNumber(step, "cadenceMaxRpm");
            return new double[]{Math.min(low, high), Math.max(low, high)};
        }
        if ("power_zone".equals(targetName)) {
            double low = requireNumber(step, "powerMinWatts");
            double high = requireNumber(step, "powerMaxWatts");
            return new double[]{Math.min(low, high), Math.max(low, high)};
        }
        throw new WorkoutParseException("Unsupported target \"" + targetName + "\"; use an explicit "
                + "{\"id\":N,\"key\":\"...\",\"valueLow\":..,\"valueHigh\":..} instead.");
    }

    /** Converts a "mm:ss" per-km pace string into meters/second. */
    private static double paceToMetersPerSecond(String paceMinPerKm) {
        String[] parts = paceMinPerKm.split(":");
        if (parts.length != 2) {
            throw new WorkoutParseException("Pace must be in \"mm:ss\" format, got \"" + paceMinPerKm + "\".");
        }
        int minutes = Integer.parseInt(parts[0].trim());
        int seconds = Integer.parseInt(parts[1].trim());
        double totalSeconds = minutes * 60.0 + seconds;
        if (totalSeconds <= 0) {
            throw new WorkoutParseException("Pace must be greater than zero.");
        }
        return 1000.0 / totalSeconds;
    }

    private static TypeRef explicitTypeRef(Map<?, ?> map) {
        Object id = map.get("id");
        Object key = map.get("key");
        if (!(id instanceof Number) || !(key instanceof String)) {
            throw new WorkoutParseException("Explicit type reference needs numeric \"id\" and string \"key\".");
        }
        return new TypeRef(((Number) id).intValue(), (String) key);
    }

    private static String requireString(Map<String, Object> map, String field) {
        Object value = map.get(field);
        if (!(value instanceof String s) || s.isBlank()) {
            throw new WorkoutParseException("Missing or invalid required field \"" + field + "\".");
        }
        return s;
    }

    private static double requireNumber(Map<String, Object> map, String field) {
        Object value = map.get(field);
        if (!(value instanceof Number n)) {
            throw new WorkoutParseException("Missing or invalid required numeric field \"" + field + "\".");
        }
        return n.doubleValue();
    }
}
