package dmx.fun.jakarta.jaxb;

import dmx.fun.Option;
import jakarta.json.bind.adapter.JsonbAdapter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.NullMarked;

/**
 * Jakarta JSON-B adapter for {@link Option}.
 *
 * <p>JSON shapes:
 * <ul>
 *   <li>{@code Option.some(v)} ↔ {@code {"value": v}}</li>
 *   <li>{@code Option.none()} ↔ {@code {}}</li>
 * </ul>
 */
@NullMarked
@SuppressWarnings("rawtypes")
public final class OptionJsonbAdapter implements JsonbAdapter<Option, Map<String, Object>> {

    /**
     * Creates a new instance.
     */
    public OptionJsonbAdapter() {
    }

    @Override
    public Map<String, Object> adaptToJson(Option obj) throws Exception {
        return ((Option<?>) obj).map(o -> {
                var map = new LinkedHashMap<String, Object>();
                map.put("value", o);
                return (Map<String, Object>) map;
            })
            .getOrElse(Map.of());
    }

    @Override
    public Option adaptFromJson(Map<String, Object> obj) throws Exception {
        for (var key : obj.keySet()) {
            if (!"value".equals(key)) {
                throw new IllegalArgumentException("Unknown key in Option JSON: '" + key + "'; only 'value' is allowed");
            }
        }
        return Option.ofNullable(obj.get("value"));
    }
}
