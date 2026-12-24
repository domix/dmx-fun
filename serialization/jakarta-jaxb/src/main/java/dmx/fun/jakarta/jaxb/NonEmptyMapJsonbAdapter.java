package dmx.fun.jakarta.jaxb;

import dmx.fun.NonEmptyMap;
import jakarta.json.bind.adapter.JsonbAdapter;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.NullMarked;

/**
 * Jakarta JSON-B adapter for {@link NonEmptyMap}.
 *
 * <p>JSON shape: a JSON object with at least one property, head entry first, e.g.
 * {@code {"a": 1, "b": 2}}. Keys are written with {@link String#valueOf(Object)} and read back
 * as strings.
 *
 * <p>The adapter does not know the type that the field declares: values are read as generic JSON
 * values, that is {@code String}, {@code Boolean}, {@code BigDecimal}, {@code Map} or
 * {@code List}. Declare one of those, or convert them with {@code mapValues}.
 *
 * <p>The adapter is declared for the raw type because Yasson does not match a registered
 * adapter declared with wildcards. For a field of a parameterized type, annotate the field:
 * <pre>{@code
 * @JsonbTypeAdapter(NonEmptyMapJsonbAdapter.class)
 * public NonEmptyMap<String, String> labels;
 * }</pre>
 */
@NullMarked
@SuppressWarnings("rawtypes")
public final class NonEmptyMapJsonbAdapter implements JsonbAdapter<NonEmptyMap, LinkedHashMap<String, Object>> {
    // LinkedHashMap, not Map: Yasson fills a HashMap for Map, which loses the head entry.

    /** Creates a new instance. */
    public NonEmptyMapJsonbAdapter() {}

    /**
     * Copies the entries, head first, with their keys as strings.
     *
     * @throws IllegalArgumentException if two keys have the same string form, since one of the
     *                                  entries would be lost
     */
    @Override
    public LinkedHashMap<String, Object> adaptToJson(NonEmptyMap obj) throws Exception {
        var map = new LinkedHashMap<String, Object>();
        for (Map.Entry<?, ?> entry : ((NonEmptyMap<?, ?>) obj).toMap().entrySet()) {
            var key = String.valueOf(entry.getKey());
            if (map.putIfAbsent(key, entry.getValue()) != null) {
                throw new IllegalArgumentException(
                    "Cannot serialize NonEmptyMap with more than one key written as '" + key + "'");
            }
        }
        return map;
    }

    /**
     * Builds the map from the properties of the JSON object.
     *
     * @throws IllegalArgumentException if the object is empty or has a {@code null} value
     */
    @Override
    public NonEmptyMap adaptFromJson(LinkedHashMap<String, Object> obj) throws Exception {
        for (var entry : obj.entrySet()) {
            if (entry.getValue() == null) {
                throw new IllegalArgumentException(
                    "Cannot deserialize NonEmptyMap with a null value for key '" + entry.getKey() + "'");
            }
        }
        return NonEmptyMap.fromMap(obj).getOrThrow(
            () -> new IllegalArgumentException("Cannot deserialize empty JSON object as NonEmptyMap"));
    }
}
