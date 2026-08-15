package cc.engeld.garmin.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A full Garmin Connect workout: a name, a sport, and an ordered list of steps. */
public final class Workout {

    public final String name;
    public final TypeRef sport;
    public final List<WorkoutStep> steps;

    public Workout(String name, TypeRef sport, List<WorkoutStep> steps) {
        this.name = name;
        this.sport = sport;
        this.steps = steps;
    }

    /** Builds the JSON payload accepted by {@code POST /workout-service/workout}. */
    public Map<String, Object> toApiPayload() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("workoutName", name);
        payload.put("sportType", sport.toJson("sportTypeId", "sportTypeKey"));

        Map<String, Object> segment = new LinkedHashMap<>();
        segment.put("segmentOrder", 1);
        segment.put("sportType", sport.toJson("sportTypeId", "sportTypeKey"));

        List<Map<String, Object>> stepJson = new ArrayList<>();
        int[] order = {0};
        for (WorkoutStep step : steps) {
            order[0]++;
            stepJson.add(step.toJson(order[0], order));
        }
        segment.put("workoutSteps", stepJson);

        payload.put("workoutSegments", List.of(segment));
        return payload;
    }
}
