package dmx.fun.jakarta.jaxb;

import dmx.fun.NonEmptySet;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.adapters.XmlAdapter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * JAXB {@link XmlAdapter} for {@link NonEmptySet}.
 *
 * <p>XML shape: one repeated {@code <item>} child per element, head first, as in
 * {@link NonEmptyListXmlAdapter}. Repeated items collapse into one when unmarshalling. A set
 * with two elements that have the same string form cannot be marshalled, since one of them
 * would be lost.
 * <pre>{@code
 * <!-- NonEmptySet.of("a", Set.of("b")) -->
 * <field><item>a</item><item>b</item></field>
 * }</pre>
 *
 * <p>An element without any {@code <item>} child cannot be unmarshalled, since a
 * {@link NonEmptySet} always holds at least one element. The adapter throws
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
 * @XmlJavaTypeAdapter(NonEmptySetXmlAdapter.class)
 * NonEmptySet<String> roles;
 * }</pre>
 */
@NullMarked
public final class NonEmptySetXmlAdapter
    extends XmlAdapter<NonEmptySetXmlAdapter.NonEmptySetElement, NonEmptySet<?>> {

    /** Creates a new instance. */
    public NonEmptySetXmlAdapter() {}

    /** JAXB-mapped element for {@link NonEmptySet}. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class NonEmptySetElement {
        /** The set elements, head first; must hold at least one item to unmarshal. */
        @XmlElement(name = "item", nillable = true)
        public List<String> items = new ArrayList<>();

        /** JAXB-required no-arg constructor. */
        public NonEmptySetElement() {}
    }

    @Override
    public NonEmptySet<?> unmarshal(@Nullable NonEmptySetElement v) throws Exception {
        if (v == null || v.items == null || v.items.isEmpty()) {
            throw new IllegalArgumentException("Cannot deserialize XML element without <item> children as NonEmptySet");
        }
        var items = new LinkedHashSet<>(v.items);
        if (items.contains(null)) {
            throw new IllegalArgumentException("Cannot deserialize NonEmptySet with a null <item>");
        }
        return NonEmptySet.fromSet(items).get();
    }

    @Override
    public @Nullable NonEmptySetElement marshal(@Nullable NonEmptySet<?> v) throws Exception {
        if (v == null) {
            return null;
        }
        var items = new LinkedHashSet<String>();
        for (var item : v) {
            var text = String.valueOf(item);
            if (!items.add(text)) {
                throw new IllegalArgumentException(
                    "Cannot serialize NonEmptySet with more than one element written as '" + text + "'");
            }
        }
        var element = new NonEmptySetElement();
        element.items.addAll(items);
        return element;
    }
}
