package cc.engeld.garmin.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A Garmin Connect "typed" reference: every enum-like field in the workout
 * API (sport, step type, end condition, target type, ...) is sent as an
 * object with a numeric id and a string key, e.g.
 * {@code {"stepTypeId": 3, "stepTypeKey": "interval"}}.
 */
public final class TypeRef {
    public final int id;
    public final String key;

    public TypeRef(int id, String key) {
        this.id = id;
        this.key = key;
    }

    public Map<String, Object> toJson(String idField, String keyField) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put(idField, id);
        map.put(keyField, key);
        return map;
    }
}
