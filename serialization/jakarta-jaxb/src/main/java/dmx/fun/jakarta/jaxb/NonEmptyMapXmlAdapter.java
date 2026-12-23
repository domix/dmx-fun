package dmx.fun.jakarta.jaxb;

import dmx.fun.NonEmptyMap;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.adapters.XmlAdapter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * JAXB {@link XmlAdapter} for {@link NonEmptyMap}.
 *
 * <p>XML shape: one repeated {@code <entry>} child per entry, head first, with the same
 * {@code <key>} and {@code <value>} children that JAXB uses for a {@code Map}.
 * <pre>{@code
 * <!-- NonEmptyMap.of("a", 1, Map.of("b", 2)) -->
 * <field>
 *   <entry><key>a</key><value>1</value></entry>
 *   <entry><key>b</key><value>2</value></entry>
 * </field>
 * }</pre>
 *
 * <p>When a key is repeated, the last value wins. An entry without {@code <key>} or
 * {@code <value>} is rejected like an empty element. A map with two keys that have the same
 * string form cannot be marshalled, since one of the entries would be lost.
 *
 * <p>An element without any {@code <entry>} child cannot be unmarshalled, since a
 * {@link NonEmptyMap} always holds at least one entry. The adapter throws
 * {@link IllegalArgumentException}, but JAXB reports an adapter exception as a
 * validation event, and the default {@link jakarta.xml.bind.Unmarshaller} goes on
 * and leaves the field {@code null}. To make such input fail, set a
 * {@link jakarta.xml.bind.ValidationEventHandler} that returns {@code false}:
 * <pre>{@code
 * unmarshaller.setEventHandler(event -> false);
 * }</pre>
 *
 * <p>Usage:
 * <pre>{@code
 * @XmlJavaTypeAdapter(NonEmptyMapXmlAdapter.class)
 * NonEmptyMap<String, String> labels;
 * }</pre>
 */
@NullMarked
public final class NonEmptyMapXmlAdapter
    extends XmlAdapter<NonEmptyMapXmlAdapter.NonEmptyMapElement, NonEmptyMap<?, ?>> {

    /** Creates a new instance. */
    public NonEmptyMapXmlAdapter() {}

    /** JAXB-mapped element for {@link NonEmptyMap}. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class NonEmptyMapElement {
        /** The map entries, head first; must hold at least one entry to unmarshal. */
        @XmlElement(name = "entry")
        public List<EntryElement> entries = new ArrayList<>();

        /** JAXB-required no-arg constructor. */
        public NonEmptyMapElement() {}
    }

    /** JAXB-mapped element for one entry. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class EntryElement {
        /** The key; {@code null} when the XML has no {@code <key>}. */
        @XmlElement(nillable = true)
        public @Nullable String key;
        /** The value; {@code null} when the XML has no {@code <value>}. */
        @XmlElement(nillable = true)
        public @Nullable String value;

        /** JAXB-required no-arg constructor. */
        public EntryElement() {}
    }

    @Override
    public NonEmptyMap<?, ?> unmarshal(@Nullable NonEmptyMapElement v) throws Exception {
        if (v == null || v.entries == null || v.entries.isEmpty()) {
            throw new IllegalArgumentException("Cannot deserialize XML element without <entry> children as NonEmptyMap");
        }
        var map = new LinkedHashMap<String, String>();
        for (var entry : v.entries) {
            if (entry == null || entry.key == null || entry.value == null) {
                throw new IllegalArgumentException(
                    "Cannot deserialize NonEmptyMap with an <entry> without <key> or <value>");
            }
            map.put(entry.key, entry.value);
        }
        return NonEmptyMap.fromMap(map).get();
    }

    @Override
    public @Nullable NonEmptyMapElement marshal(@Nullable NonEmptyMap<?, ?> v) throws Exception {
        if (v == null) {
            return null;
        }
        var keys = new HashSet<String>();
        var element = new NonEmptyMapElement();
        for (var entry : v.toMap().entrySet()) {
            var key = String.valueOf(entry.getKey());
            if (!keys.add(key)) {
                throw new IllegalArgumentException(
                    "Cannot serialize NonEmptyMap with more than one key written as '" + key + "'");
            }
            var entryElement = new EntryElement();
            entryElement.key = key;
            entryElement.value = String.valueOf(entry.getValue());
            element.entries.add(entryElement);
        }
        return element;
    }
}
