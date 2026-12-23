package dmx.fun.jakarta.jaxb;

import dmx.fun.Either;
import dmx.fun.NonEmptyList;
import dmx.fun.NonEmptyMap;
import dmx.fun.NonEmptySet;
import dmx.fun.Option;
import dmx.fun.Result;
import dmx.fun.Try;
import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.UnmarshalException;
import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.adapters.XmlJavaTypeAdapter;
import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class XmlAdaptersTest {

    // -----------------------------------------------------------------------
    // DmxFunXmlAdapters.all()
    // -----------------------------------------------------------------------

    @Test
    void allReturnsSevenAdapters() {
        assertThat(DmxFunXmlAdapters.all()).hasSize(7);
    }

    // -----------------------------------------------------------------------
    // Option
    // -----------------------------------------------------------------------

    @Nested
    class OptionXmlAdapterTests {

        private final OptionXmlAdapter adapter = new OptionXmlAdapter();

        @Test
        void someMarshalsToElementWithValue() throws Exception {
            var element = adapter.marshal(Option.some("alice"));
            assertThat(element).isNotNull();
            assertThat(element.value).isEqualTo("alice");
        }

        @Test
        void noneMarshalsToNull() throws Exception {
            var element = adapter.marshal(Option.none());
            assertThat(element).isNull();
        }

        @Test
        void nullMarshalsToNull() throws Exception {
            var element = adapter.marshal(null);
            assertThat(element).isNull();
        }

        @Test
        void elementWithValueUnmarshalsAsSome() throws Exception {
            var element = new OptionXmlAdapter.OptionElement();
            element.value = "bob";
            var result = adapter.unmarshal(element);
            assertThat(result).isSome();
            assertThat(result.get()).isEqualTo("bob");
        }

        @Test
        void elementWithNullValueUnmarshalsAsNone() throws Exception {
            var element = new OptionXmlAdapter.OptionElement();
            var result = adapter.unmarshal(element);
            assertThat(result).isNone();
        }

        @Test
        void nullElementUnmarshalsAsNone() throws Exception {
            var result = adapter.unmarshal(null);
            assertThat(result).isNone();
        }
    }

    // -----------------------------------------------------------------------
    // Result
    // -----------------------------------------------------------------------

    @Nested
    class ResultXmlAdapterTests {

        private final ResultXmlAdapter adapter = new ResultXmlAdapter();

        @Test
        void okMarshalsToElementWithOkChild() throws Exception {
            var element = adapter.marshal(Result.ok(42));
            assertThat(element).isNotNull();
            assertThat(element.ok).isEqualTo("42");
            assertThat(element.err).isNull();
        }

        @Test
        void errMarshalsToElementWithErrChild() throws Exception {
            var element = adapter.marshal(Result.err("oops"));
            assertThat(element).isNotNull();
            assertThat(element.ok).isNull();
            assertThat(element.err).isEqualTo("oops");
        }

        @Test
        void nullMarshalsToNull() throws Exception {
            var element = adapter.marshal(null);
            assertThat(element).isNull();
        }

        @Test
        void elementWithOkUnmarshalsAsOk() throws Exception {
            var element = new ResultXmlAdapter.ResultElement();
            element.ok = "val";
            var result = adapter.unmarshal(element);
            assertThat(result).isOk();
        }

        @Test
        void elementWithErrUnmarshalsAsErr() throws Exception {
            var element = new ResultXmlAdapter.ResultElement();
            element.err = "fail";
            var result = adapter.unmarshal(element);
            assertThat(result).isErr();
        }

        @Test
        void nullElementThrows() {
            assertThatThrownBy(() -> adapter.unmarshal(null))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void elementWithBothChildrenThrows() {
            var element = new ResultXmlAdapter.ResultElement();
            element.ok = "v";
            element.err = "e";
            assertThatThrownBy(() -> adapter.unmarshal(element))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
        }

        @Test
        void elementWithNeitherChildThrows() {
            assertThatThrownBy(() -> adapter.unmarshal(new ResultXmlAdapter.ResultElement()))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // -----------------------------------------------------------------------
    // Try
    // -----------------------------------------------------------------------

    @Nested
    class TryXmlAdapterTests {

        private final TryXmlAdapter adapter = new TryXmlAdapter();

        @Test
        void successMarshalsToElementWithValueChild() throws Exception {
            var element = adapter.marshal(Try.success("done"));
            assertThat(element).isNotNull();
            assertThat(element.value).isEqualTo("done");
            assertThat(element.error).isNull();
        }

        @Test
        void failureMarshalsToElementWithErrorChild() throws Exception {
            var element = adapter.marshal(Try.failure(new RuntimeException("boom")));
            assertThat(element).isNotNull();
            assertThat(element.value).isNull();
            assertThat(element.error).isEqualTo("boom");
        }

        @Test
        void failureWithNullMessageFallsBackToClassName() throws Exception {
            var element = adapter.marshal(Try.failure(new NullPointerException()));
            assertThat(element).isNotNull();
            assertThat(element.value).isNull();
            assertThat(element.error).isEqualTo("NullPointerException");
        }

        @Test
        void failureWithNullMessageRoundTripsAsFailure() throws Exception {
            var result = adapter.unmarshal(adapter.marshal(Try.failure(new NullPointerException())));
            assertThat(result).isFailure();
            assertThat(result.getCause().getMessage()).isEqualTo("NullPointerException");
        }

        @Test
        void nullMarshalsToNull() throws Exception {
            var element = adapter.marshal(null);
            assertThat(element).isNull();
        }

        @Test
        void elementWithValueUnmarshalsAsSuccess() throws Exception {
            var element = new TryXmlAdapter.TryElement();
            element.value = "ok";
            var result = adapter.unmarshal(element);
            assertThat(result).isSuccess();
        }

        @Test
        void elementWithErrorUnmarshalsAsFailure() throws Exception {
            var element = new TryXmlAdapter.TryElement();
            element.error = "oops";
            var result = adapter.unmarshal(element);
            assertThat(result).isFailure();
        }

        @Test
        void nullElementUnmarshalsAsFailure() throws Exception {
            var result = adapter.unmarshal(null);
            assertThat(result).isFailure();
        }

        @Test
        void elementWithBothChildrenUnmarshalsAsFailure() throws Exception {
            var element = new TryXmlAdapter.TryElement();
            element.value = "v";
            element.error = "e";
            var result = adapter.unmarshal(element);
            assertThat(result).isFailure();
            assertThat(result.getCause().getMessage()).contains("Ambiguous");
        }
    }

    // -----------------------------------------------------------------------
    // Either
    // -----------------------------------------------------------------------

    @Nested
    class EitherXmlAdapterTests {

        private final EitherXmlAdapter adapter = new EitherXmlAdapter();

        @Test
        void rightMarshalsToElementWithRightChild() throws Exception {
            var element = adapter.marshal(Either.right("yes"));
            assertThat(element).isNotNull();
            assertThat(element.right).isEqualTo("yes");
            assertThat(element.left).isNull();
        }

        @Test
        void leftMarshalsToElementWithLeftChild() throws Exception {
            var element = adapter.marshal(Either.left("no"));
            assertThat(element).isNotNull();
            assertThat(element.left).isEqualTo("no");
            assertThat(element.right).isNull();
        }

        @Test
        void nullMarshalsToNull() throws Exception {
            var element = adapter.marshal(null);
            assertThat(element).isNull();
        }

        @Test
        void elementWithRightUnmarshalsAsRight() throws Exception {
            var element = new EitherXmlAdapter.EitherElement();
            element.right = "r";
            var result = adapter.unmarshal(element);
            assertThat(result).isRight();
        }

        @Test
        void elementWithLeftUnmarshalsAsLeft() throws Exception {
            var element = new EitherXmlAdapter.EitherElement();
            element.left = "l";
            var result = adapter.unmarshal(element);
            assertThat(result).isLeft();
        }

        @Test
        void nullElementThrows() {
            assertThatThrownBy(() -> adapter.unmarshal(null))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void elementWithBothChildrenThrows() {
            var element = new EitherXmlAdapter.EitherElement();
            element.left = "l";
            element.right = "r";
            assertThatThrownBy(() -> adapter.unmarshal(element))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
        }

        @Test
        void elementWithNeitherChildThrows() {
            assertThatThrownBy(() -> adapter.unmarshal(new EitherXmlAdapter.EitherElement()))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // -----------------------------------------------------------------------
    // NonEmptyList
    // -----------------------------------------------------------------------

    /** Root element used to run {@link NonEmptyListXmlAdapter} through a real JAXB context. */
    @XmlRootElement(name = "record")
    @XmlAccessorType(XmlAccessType.FIELD)
    public static class TagsRecord {
        @XmlJavaTypeAdapter(NonEmptyListXmlAdapter.class)
        public NonEmptyList<?> tags;

        public TagsRecord() {}
    }

    @Nested
    class NonEmptyListXmlAdapterTests {

        private final NonEmptyListXmlAdapter adapter = new NonEmptyListXmlAdapter();

        @Test
        void marshalsToOneItemPerElementHeadFirst() throws Exception {
            var element = adapter.marshal(NonEmptyList.of("a", List.of("b", "c")));
            assertThat(element).isNotNull();
            assertThat(element.items).containsExactly("a", "b", "c");
        }

        @Test
        void singletonMarshalsToOneItem() throws Exception {
            var element = adapter.marshal(NonEmptyList.singleton(42));
            assertThat(element).isNotNull();
            assertThat(element.items).containsExactly("42");
        }

        @Test
        void nullMarshalsToNull() throws Exception {
            var element = adapter.marshal(null);
            assertThat(element).isNull();
        }

        @Test
        void elementWithItemsUnmarshalsHeadAndTail() throws Exception {
            var element = new NonEmptyListXmlAdapter.NonEmptyListElement();
            element.items.addAll(List.of("x", "y"));
            var result = adapter.unmarshal(element);
            assertThat(result.toList()).isEqualTo(List.of("x", "y"));
        }

        @Test
        void elementWithoutItemsThrows() {
            assertThatThrownBy(() -> adapter.unmarshal(new NonEmptyListXmlAdapter.NonEmptyListElement()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("NonEmptyList");
        }

        @Test
        void nullElementThrows() {
            assertThatThrownBy(() -> adapter.unmarshal(null))
                .isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void roundTripsThroughJaxb() throws Exception {
            var context = JAXBContext.newInstance(TagsRecord.class);
            var record = new TagsRecord();
            record.tags = NonEmptyList.of("a", List.of("b", "c"));

            var xml = new StringWriter();
            context.createMarshaller().marshal(record, xml);
            assertThat(xml.toString())
                .contains("<tags><item>a</item><item>b</item><item>c</item></tags>");

            var back = (TagsRecord) context.createUnmarshaller().unmarshal(new StringReader(xml.toString()));
            assertThat(back.tags.toList()).isEqualTo(List.of("a", "b", "c"));
        }

        @Test
        void emptyListElementFailsToUnmarshalThroughJaxb() throws Exception {
            var context = JAXBContext.newInstance(TagsRecord.class);
            var unmarshaller = context.createUnmarshaller();
            var errors = new ArrayList<String>();
            unmarshaller.setEventHandler(event -> {
                errors.add(event.getMessage());
                return true;
            });

            var back = (TagsRecord) unmarshaller.unmarshal(new StringReader("<record><tags/></record>"));

            assertThat(back.tags).isNull();
            assertThat(errors).anySatisfy(message -> assertThat(message).contains("NonEmptyList"));
        }

        @Test
        void emptyListElementThrowsWhenEventHandlerStops() throws Exception {
            var unmarshaller = JAXBContext.newInstance(TagsRecord.class).createUnmarshaller();
            unmarshaller.setEventHandler(event -> false);

            assertThatThrownBy(() -> unmarshaller.unmarshal(new StringReader("<record><tags/></record>")))
                .isInstanceOf(UnmarshalException.class)
                .hasRootCauseInstanceOf(IllegalArgumentException.class);
        }
    }

    // -----------------------------------------------------------------------
    // NonEmptySet and NonEmptyMap
    // -----------------------------------------------------------------------

    @XmlRootElement(name = "record")
    @XmlAccessorType(XmlAccessType.FIELD)
    static class NonEmptyRecord {
        @XmlJavaTypeAdapter(NonEmptySetXmlAdapter.class)
        NonEmptySet<String> set;
        @XmlJavaTypeAdapter(NonEmptyMapXmlAdapter.class)
        NonEmptyMap<String, String> map;
    }

    private static String write(NonEmptyRecord record) throws Exception {
        var xml = new StringWriter();
        JAXBContext.newInstance(NonEmptyRecord.class).createMarshaller().marshal(record, xml);
        return xml.toString();
    }

    private static NonEmptyRecord read(String content) throws Exception {
        var unmarshaller = JAXBContext.newInstance(NonEmptyRecord.class).createUnmarshaller();
        unmarshaller.setEventHandler(_ -> false);
        return (NonEmptyRecord) unmarshaller.unmarshal(new StringReader("<record>" + content + "</record>"));
    }

    private static String nil(String name) {
        return "<" + name + " xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:nil=\"true\"/>";
    }

    private static void assertReadFails(String content, String message) {
        assertThatThrownBy(() -> read(content))
            .isInstanceOf(UnmarshalException.class)
            .hasRootCauseInstanceOf(IllegalArgumentException.class)
            .hasRootCauseMessage(message);
    }

    @Nested
    class NonEmptySetXmlAdapterTests {

        private final NonEmptySetXmlAdapter adapter = new NonEmptySetXmlAdapter();

        @Test
        void roundTripsThroughJaxbHeadFirst() throws Exception {
            var xml = "<set><item>zulu</item><item>mike</item><item>alpha</item></set>";
            var record = read(xml);

            assertThat(record.set.head()).isEqualTo("zulu");
            assertThat(record.set.toSet()).containsExactly("zulu", "mike", "alpha");
            assertThat(write(record)).contains(xml);
        }

        @Test
        void repeatedItemsCollapse() throws Exception {
            assertThat(read("<set><item>b</item><item>a</item><item>b</item></set>").set.toSet())
                .containsExactly("b", "a");
        }

        @Test
        void elementWithoutItemsFails() {
            assertReadFails("<set/>", "Cannot deserialize XML element without <item> children as NonEmptySet");
        }

        @Test
        void nilItemFails_butEmptyItemIsAnEmptyString() throws Exception {
            assertReadFails("<set><item>a</item>" + nil("item") + "</set>",
                "Cannot deserialize NonEmptySet with a null <item>");
            assertThat(read("<set><item/></set>").set.toSet()).containsExactly("");
        }

        @Test
        void elementsWithTheSameStringFormFail() {
            var set = NonEmptySet.<Object>of(1, Set.of("1"));
            assertThatThrownBy(() -> adapter.marshal(set))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'1'");
        }

        @Test
        void nullMarshalsToNull_andFailsToUnmarshal() throws Exception {
            assertThat(adapter.marshal(null)).isNull();
            assertThatThrownBy(() -> adapter.unmarshal(null)).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class NonEmptyMapXmlAdapterTests {

        private final NonEmptyMapXmlAdapter adapter = new NonEmptyMapXmlAdapter();

        @Test
        void roundTripsThroughJaxbHeadFirst() throws Exception {
            var xml = "<map><entry><key>zulu</key><value>1</value></entry>"
                + "<entry><key>mike</key><value>2</value></entry>"
                + "<entry><key>alpha</key><value>3</value></entry></map>";
            var record = read(xml);

            assertThat(record.map.headKey()).isEqualTo("zulu");
            assertThat(record.map.toMap()).containsExactly(
                Map.entry("zulu", "1"), Map.entry("mike", "2"), Map.entry("alpha", "3"));
            assertThat(write(record)).contains(xml);
        }

        @Test
        void elementWithoutEntriesFails() {
            assertReadFails("<map/>", "Cannot deserialize XML element without <entry> children as NonEmptyMap");
        }

        @Test
        void entryWithoutKeyOrValueFails() {
            var message = "Cannot deserialize NonEmptyMap with an <entry> without <key> or <value>";
            assertReadFails("<map><entry><value>1</value></entry></map>", message);
            assertReadFails("<map><entry><key>a</key></entry></map>", message);
            assertReadFails("<map><entry>" + nil("key") + "<value>1</value></entry></map>", message);
            assertReadFails("<map><entry><key>a</key>" + nil("value") + "</entry></map>", message);
        }

        @Test
        void keysWithTheSameStringFormFail() {
            var map = NonEmptyMap.<Object, String>of(1, "number", Map.of("1", "text"));
            assertThatThrownBy(() -> adapter.marshal(map))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'1'");
        }

        @Test
        void nullMarshalsToNull_andFailsToUnmarshal() throws Exception {
            assertThat(adapter.marshal(null)).isNull();
            assertThatThrownBy(() -> adapter.unmarshal(null)).isInstanceOf(IllegalArgumentException.class);
        }
    }
}
