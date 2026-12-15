package dmx.fun.jakarta.jaxb;

import dmx.fun.NonEmptyList;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.adapters.XmlAdapter;
import java.util.ArrayList;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/**
 * JAXB {@link XmlAdapter} for {@link NonEmptyList}.
 *
 * <p>XML shape: one repeated {@code <item>} child per element, head first.
 * <pre>{@code
 * <!-- NonEmptyList.of("a", List.of("b", "c")) -->
 * <field><item>a</item><item>b</item><item>c</item></field>
 * }</pre>
 *
 * <p>An element without any {@code <item>} child cannot be unmarshalled, since a
 * {@link NonEmptyList} always holds at least one element. The adapter throws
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
 * @XmlJavaTypeAdapter(NonEmptyListXmlAdapter.class)
 * NonEmptyList<String> tags;
 * }</pre>
 */
@NullMarked
public final class NonEmptyListXmlAdapter
    extends XmlAdapter<NonEmptyListXmlAdapter.NonEmptyListElement, NonEmptyList<?>> {

    /** Creates a new instance. */
    public NonEmptyListXmlAdapter() {}

    /** JAXB-mapped element for {@link NonEmptyList}. */
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class NonEmptyListElement {
        /** The list elements, head first; must hold at least one item to unmarshal. */
        @XmlElement(name = "item")
        public List<String> items = new ArrayList<>();

        /** JAXB-required no-arg constructor. */
        public NonEmptyListElement() {}
    }

    @Override
    public NonEmptyList<?> unmarshal(@Nullable NonEmptyListElement v) throws Exception {
        if (v == null || v.items == null || v.items.isEmpty()) {
            throw new IllegalArgumentException("Cannot deserialize XML element without <item> children as NonEmptyList");
        }
        return NonEmptyList.of(
            v.items.getFirst(),
            v.items.subList(1, v.items.size())
        );
    }

    @Override
    public @Nullable NonEmptyListElement marshal(@Nullable NonEmptyList<?> v) throws Exception {
        if (v == null) {
            return null;
        }
        var element = new NonEmptyListElement();
        element.items.add(String.valueOf(v.head()));
        for (var item : v.tail()) {
            element.items.add(String.valueOf(item));
        }
        return element;
    }
}
