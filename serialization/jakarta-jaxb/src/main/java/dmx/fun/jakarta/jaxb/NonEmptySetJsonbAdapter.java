package dmx.fun.jakarta.jaxb;

import dmx.fun.NonEmptySet;
import jakarta.json.bind.adapter.JsonbAdapter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.jspecify.annotations.NullMarked;

/**
 * Jakarta JSON-B adapter for {@link NonEmptySet}.
 *
 * <p>JSON shape: a JSON array with at least one element, head first, e.g.
 * {@code ["a", "b", "c"]}. Repeated elements collapse into one when reading.
 *
 * <p>The adapter does not know the type that the field declares: elements are read as generic JSON
 * values, that is {@code String}, {@code Boolean}, {@code BigDecimal}, {@code Map} or
 * {@code List}. Declare one of those, or convert them with {@code map}.
 *
 * <p>The adapter is declared for the raw type because Yasson does not match a registered
 * adapter declared with wildcards. For a field of a parameterized type, annotate the field:
 * <pre>{@code
 * @JsonbTypeAdapter(NonEmptySetJsonbAdapter.class)
 * public NonEmptySet<String> roles;
 * }</pre>
 */
@NullMarked
@SuppressWarnings("rawtypes")
public final class NonEmptySetJsonbAdapter implements JsonbAdapter<NonEmptySet, List<Object>> {

    /** Creates a new instance. */
    public NonEmptySetJsonbAdapter() {}

    @Override
    public List<Object> adaptToJson(NonEmptySet obj) throws Exception {
        var list = new ArrayList<>();
        for (Object element : obj) {
            list.add(element);
        }
        return list;
    }

    /**
     * Builds the set from the elements of the JSON array.
     *
     * @throws IllegalArgumentException if the array is empty or has a {@code null} element
     */
    @Override
    public NonEmptySet adaptFromJson(List<Object> obj) throws Exception {
        var elements = new LinkedHashSet<>(obj);
        if (elements.contains(null)) {
            throw new IllegalArgumentException("Cannot deserialize NonEmptySet with a null element");
        }
        return NonEmptySet.fromSet(elements).getOrThrow(
            () -> new IllegalArgumentException("Cannot deserialize empty JSON array as NonEmptySet"));
    }
}
