package cc.engeld.garmin.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One step of a workout: either an executable step (warmup, interval,
 * recovery, cooldown, rest, other) or a repeat group containing nested steps.
 */
public final class WorkoutStep {

    public final TypeRef stepType;
    public final TypeRef endCondition;
    public final Double endConditionValue;
    public final TypeRef targetType;
    public final Double targetValueLow;
    public final Double targetValueHigh;

    /** Only set for repeat ("repeat") steps: how many times to repeat, and the nested steps. */
    public final Integer repeatCount;
    public final List<WorkoutStep> childSteps;

    private WorkoutStep(TypeRef stepType, TypeRef endCondition, Double endConditionValue,
                         TypeRef targetType, Double targetValueLow, Double targetValueHigh,
                         Integer repeatCount, List<WorkoutStep> childSteps) {
        this.stepType = stepType;
        this.endCondition = endCondition;
        this.endConditionValue = endConditionValue;
        this.targetType = targetType;
        this.targetValueLow = targetValueLow;
        this.targetValueHigh = targetValueHigh;
        this.repeatCount = repeatCount;
        this.childSteps = childSteps;
    }

    public static WorkoutStep executable(TypeRef stepType, TypeRef endCondition, double endConditionValue,
                                          TypeRef targetType, Double targetValueLow, Double targetValueHigh) {
        return new WorkoutStep(stepType, endCondition, endConditionValue, targetType,
                targetValueLow, targetValueHigh, null, null);
    }

    public static WorkoutStep repeat(int repeatCount, List<WorkoutStep> childSteps) {
        return new WorkoutStep(GarminIds.stepType("repeat"), GarminIds.endCondition("iterations"),
                (double) repeatCount, GarminIds.NO_TARGET, null, null, repeatCount, childSteps);
    }

    public boolean isRepeat() {
        return childSteps != null;
    }

    /**
     * @param stepOrder      1-based order within the flattened step list of the enclosing segment
     * @param stepOrderBox   mutable single-element counter used to assign orders to nested steps too
     */
    Map<String, Object> toJson(int stepOrder, int[] stepOrderBox) {
        Map<String, Object> json = new LinkedHashMap<>();
        if (isRepeat()) {
            json.put("type", "RepeatGroupDTO");
            json.put("stepOrder", stepOrder);
            json.put("stepType", stepType.toJson("stepTypeId", "stepTypeKey"));
            json.put("numberOfIterations", repeatCount);
            json.put("smartRepeat", false);
            List<Map<String, Object>> children = new ArrayList<>();
            for (WorkoutStep child : childSteps) {
                stepOrderBox[0]++;
                children.add(child.toJson(stepOrderBox[0], stepOrderBox));
            }
            json.put("workoutSteps", children);
        } else {
            json.put("type", "ExecutableStepDTO");
            json.put("stepOrder", stepOrder);
            json.put("stepType", stepType.toJson("stepTypeId", "stepTypeKey"));
            json.put("endCondition", endCondition.toJson("conditionTypeId", "conditionTypeKey"));
            json.put("endConditionValue", endConditionValue);
            json.put("targetType", targetType.toJson("workoutTargetTypeId", "workoutTargetTypeKey"));
            if (targetValueLow != null) {
                json.put("targetValueOne", targetValueLow);
            }
            if (targetValueHigh != null) {
                json.put("targetValueTwo", targetValueHigh);
            }
        }
        return json;
    }
}
