package dmx.fun.jakarta.jaxb;

import dmx.fun.Either;
import dmx.fun.NonEmptyList;
import dmx.fun.NonEmptyMap;
import dmx.fun.NonEmptySet;
import dmx.fun.Option;
import dmx.fun.Result;
import dmx.fun.Try;
import dmx.fun.Tuple2;
import dmx.fun.Tuple3;
import dmx.fun.Tuple4;
import dmx.fun.Validated;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.annotation.JsonbTypeAdapter;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static dmx.fun.assertj.DmxFunAssertions.assertThat;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JsonbAdaptersTest {

    // -----------------------------------------------------------------------
    // DmxFunJsonbAdapters.all()
    // -----------------------------------------------------------------------

    @Test
    void allReturnsElevenAdapters() {
        var adapters = DmxFunJsonbAdapters.all();
        assertThat(adapters).hasSize(11);
        assertThat(adapters).extracting(Object::getClass).containsExactly(
            OptionJsonbAdapter.class,
            ResultJsonbAdapter.class,
            TryJsonbAdapter.class,
            EitherJsonbAdapter.class,
            ValidatedJsonbAdapter.class,
            Tuple2JsonbAdapter.class,
            Tuple3JsonbAdapter.class,
            Tuple4JsonbAdapter.class,
            NonEmptyListJsonbAdapter.class,
            NonEmptySetJsonbAdapter.class,
            NonEmptyMapJsonbAdapter.class
        );
    }

    // -----------------------------------------------------------------------
    // Option
    // -----------------------------------------------------------------------

    @Nested
    class OptionTests {

        private final OptionJsonbAdapter adapter = new OptionJsonbAdapter();

        @Test
        void someAdaptsToMapWithValue() throws Exception {
            var map = adapter.adaptToJson(Option.some("alice"));
            assertThat(map).containsEntry("value", "alice");
        }

        @Test
        void noneAdaptsToEmptyMap() throws Exception {
            var map = adapter.adaptToJson(Option.none());
            assertThat(map).isEmpty();
        }

        @Test
        void mapWithValueAdaptsFromJsonAsSome() throws Exception {
            var result = adapter.adaptFromJson(Map.of("value", "bob"));
            assertThat(result).isSome();
            assertThat(result.get()).isEqualTo("bob");
        }

        @Test
        void emptyMapAdaptsFromJsonAsNone() throws Exception {
            var result = adapter.adaptFromJson(Map.of());
            assertThat(result).isNone();
        }

        @Test
        void unknownKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("x", "y")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown key");
        }
    }

    // -----------------------------------------------------------------------
    // Result
    // -----------------------------------------------------------------------

    @Nested
    class ResultTests {

        private final ResultJsonbAdapter adapter = new ResultJsonbAdapter();

        @Test
        void okAdaptsToMapWithOkKey() throws Exception {
            var map = adapter.adaptToJson(Result.ok(42));
            assertThat(map).containsEntry("ok", 42);
        }

        @Test
        void errAdaptsToMapWithErrKey() throws Exception {
            var map = adapter.adaptToJson(Result.err("oops"));
            assertThat(map).containsEntry("err", "oops");
        }

        @Test
        void mapWithOkKeyAdaptsFromJsonAsOk() throws Exception {
            var result = adapter.adaptFromJson(Map.of("ok", "val"));
            assertThat(result).isOk();
            assertThat(result.get()).isEqualTo("val");
        }

        @Test
        void mapWithErrKeyAdaptsFromJsonAsErr() throws Exception {
            var result = adapter.adaptFromJson(Map.of("err", "fail"));
            assertThat(result).isErr();
            assertThat(result.getError()).isEqualTo("fail");
        }

        @Test
        void bothOkAndErrKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("ok", "v", "err", "e")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expected exactly one key ('ok' or 'err')");
        }

        @Test
        void unknownKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("x", "y")))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // -----------------------------------------------------------------------
    // Try
    // -----------------------------------------------------------------------

    @Nested
    class TryTests {

        private final TryJsonbAdapter adapter = new TryJsonbAdapter();

        @Test
        void successAdaptsToMapWithValueKey() throws Exception {
            var map = adapter.adaptToJson(Try.success("done"));
            assertThat(map).containsEntry("value", "done");
        }

        @Test
        void failureAdaptsToMapWithErrorKey() throws Exception {
            var map = adapter.adaptToJson(Try.failure(new RuntimeException("boom")));
            assertThat(map).containsEntry("error", "boom");
        }

        @Test
        void failureWithNullMessageFallsBackToClassName() throws Exception {
            var map = adapter.adaptToJson(Try.failure(new NullPointerException()));
            assertThat(map).containsEntry("error", "NullPointerException");
        }

        @Test
        void mapWithValueKeyAdaptsFromJsonAsSuccess() throws Exception {
            var result = adapter.adaptFromJson(Map.of("value", "ok"));
            assertThat(result).isSuccess();
            assertThat(result.get()).isEqualTo("ok");
        }

        @Test
        void mapWithErrorKeyAdaptsFromJsonAsFailure() throws Exception {
            var result = adapter.adaptFromJson(Map.of("error", "oops"));
            assertThat(result).isFailure();
            assertThat(result.getCause().getMessage()).isEqualTo("oops");
        }

        @Test
        void nullPayloadThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("payload must not be null");
        }

        @Test
        void bothValueAndErrorKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("value", "v", "error", "e")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
        }

        @Test
        void neitherKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("x", "y")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Malformed");
        }
    }

    // -----------------------------------------------------------------------
    // Either
    // -----------------------------------------------------------------------

    @Nested
    class EitherTests {

        private final EitherJsonbAdapter adapter = new EitherJsonbAdapter();

        @Test
        void rightAdaptsToMapWithRightKey() throws Exception {
            var map = adapter.adaptToJson(Either.right("yes"));
            assertThat(map).containsEntry("right", "yes");
        }

        @Test
        void leftAdaptsToMapWithLeftKey() throws Exception {
            var map = adapter.adaptToJson(Either.left("no"));
            assertThat(map).containsEntry("left", "no");
        }

        @Test
        void mapWithRightKeyAdaptsFromJsonAsRight() throws Exception {
            var result = adapter.adaptFromJson(Map.of("right", "ok"));
            assertThat(result).isRight();
            assertThat(result.getRight()).isEqualTo("ok");
        }

        @Test
        void mapWithLeftKeyAdaptsFromJsonAsLeft() throws Exception {
            var result = adapter.adaptFromJson(Map.of("left", "err"));
            assertThat(result).isLeft();
            assertThat(result.getLeft()).isEqualTo("err");
        }

        @Test
        void bothRightAndLeftKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("right", "r", "left", "l")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
        }

        @Test
        void unknownKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("x", "y")))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // -----------------------------------------------------------------------
    // Validated
    // -----------------------------------------------------------------------

    @Nested
    class ValidatedTests {

        private final ValidatedJsonbAdapter adapter = new ValidatedJsonbAdapter();

        @Test
        void validAdaptsToMapWithValidKey() throws Exception {
            var map = adapter.adaptToJson(Validated.valid("ok"));
            assertThat(map).containsEntry("valid", "ok");
        }

        @Test
        void invalidAdaptsToMapWithInvalidKey() throws Exception {
            var map = adapter.adaptToJson(Validated.invalid("bad"));
            assertThat(map).containsEntry("invalid", "bad");
        }

        @Test
        void mapWithValidKeyAdaptsFromJsonAsValid() throws Exception {
            var result = adapter.adaptFromJson(Map.of("valid", "a"));
            assertThat(result).isValid();
            assertThat(result.get()).isEqualTo("a");
        }

        @Test
        void mapWithInvalidKeyAdaptsFromJsonAsInvalid() throws Exception {
            var result = adapter.adaptFromJson(Map.of("invalid", "e"));
            assertThat(result).isInvalid();
            assertThat(result.getError()).isEqualTo("e");
        }

        @Test
        void bothValidAndInvalidKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("valid", "a", "invalid", "e")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
        }

        @Test
        void unknownKeyThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(Map.of("x", "y")))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    // -----------------------------------------------------------------------
    // Tuple2
    // -----------------------------------------------------------------------

    @Nested
    class Tuple2Tests {

        private final Tuple2JsonbAdapter adapter = new Tuple2JsonbAdapter();

        @Test
        void adaptsToMapWithTwoKeys() throws Exception {
            var map = adapter.adaptToJson(Tuple2.of("a", 1));
            assertThat(map).containsEntry("_1", "a").containsEntry("_2", 1);
        }

        @Test
        void adaptsFromMapPreservingValues() throws Exception {
            var t = adapter.adaptFromJson(Map.of("_1", "x", "_2", "y"));
            assertThat(t._1()).isEqualTo("x");
            assertThat(t._2()).isEqualTo("y");
        }
    }

    // -----------------------------------------------------------------------
    // Tuple3
    // -----------------------------------------------------------------------

    @Nested
    class Tuple3Tests {

        private final Tuple3JsonbAdapter adapter = new Tuple3JsonbAdapter();

        @Test
        void adaptsToMapWithThreeKeys() throws Exception {
            var map = adapter.adaptToJson(Tuple3.of("a", "b", "c"));
            assertThat(map).containsEntry("_1", "a").containsEntry("_2", "b").containsEntry("_3", "c");
        }

        @Test
        void adaptsFromMapPreservingValues() throws Exception {
            var t = adapter.adaptFromJson(Map.of("_1", 1, "_2", 2, "_3", 3));
            assertThat(t._1()).isEqualTo(1);
            assertThat(t._2()).isEqualTo(2);
            assertThat(t._3()).isEqualTo(3);
        }
    }

    // -----------------------------------------------------------------------
    // Tuple4
    // -----------------------------------------------------------------------

    @Nested
    class Tuple4Tests {

        private final Tuple4JsonbAdapter adapter = new Tuple4JsonbAdapter();

        @Test
        void adaptsToMapWithFourKeys() throws Exception {
            var map = adapter.adaptToJson(Tuple4.of("a", "b", "c", "d"));
            assertThat(map).containsEntry("_1", "a").containsEntry("_2", "b")
                .containsEntry("_3", "c").containsEntry("_4", "d");
        }

        @Test
        void adaptsFromMapPreservingValues() throws Exception {
            var t = adapter.adaptFromJson(Map.of("_1", 1, "_2", 2, "_3", 3, "_4", 4));
            assertThat(t._1()).isEqualTo(1);
            assertThat(t._2()).isEqualTo(2);
            assertThat(t._3()).isEqualTo(3);
            assertThat(t._4()).isEqualTo(4);
        }
    }

    // -----------------------------------------------------------------------
    // NonEmptyList
    // -----------------------------------------------------------------------

    @Nested
    class NonEmptyListTests {

        private final NonEmptyListJsonbAdapter adapter = new NonEmptyListJsonbAdapter();

        @Test
        void adaptsToListPreservingOrder() throws Exception {
            var nel = NonEmptyList.of("a", List.of("b", "c"));
            var list = adapter.adaptToJson(nel);
            assertThat(list).containsExactly("a", "b", "c");
        }

        @Test
        void singletonAdaptsToSingleElementList() throws Exception {
            var list = adapter.adaptToJson(NonEmptyList.of("x", List.of()));
            assertThat(list).containsExactly("x");
        }

        @Test
        void adaptsFromListWithMultipleElements() throws Exception {
            var nel = adapter.adaptFromJson(List.of("x", "y", "z"));
            assertThat(nel.head()).isEqualTo("x");
            assertThat(nel.tail().toArray()).containsExactly("y", "z");
        }

        @Test
        void adaptsFromSingletonList() throws Exception {
            var nel = adapter.adaptFromJson(List.of("only"));
            assertThat(nel.head()).isEqualTo("only");
            assertThat(nel.tail()).isEmpty();
        }

        @Test
        void emptyListThrows() {
            assertThatThrownBy(() -> adapter.adaptFromJson(List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("empty");
        }
    }

    // -----------------------------------------------------------------------
    // NonEmptySet and NonEmptyMap
    // -----------------------------------------------------------------------

    /** Goes through a real {@link Jsonb}, as an application does. */
    public static class NonEmptyRecord {
        @JsonbTypeAdapter(NonEmptySetJsonbAdapter.class)
        public NonEmptySet<String> set;
        @JsonbTypeAdapter(NonEmptyMapJsonbAdapter.class)
        public NonEmptyMap<String, String> map;
    }

    /** The adapters do not see the declared element type. */
    public static class TypedRecord {
        @JsonbTypeAdapter(NonEmptySetJsonbAdapter.class)
        public NonEmptySet<Integer> set;
        @JsonbTypeAdapter(NonEmptyMapJsonbAdapter.class)
        public NonEmptyMap<String, NonEmptyRecord> map;
    }

    @Test
    void nonEmptySetAndMapReadGenericJsonValues_whateverTypeTheFieldDeclares() throws Exception {
        try (var jsonb = JsonbBuilder.create()) {
            var record = jsonb.fromJson("{\"set\":[1],\"map\":{\"a\":{\"x\":\"y\"}}}", TypedRecord.class);

            assertThat((Object) ((NonEmptySet<?>) record.set).head()).isEqualTo(BigDecimal.ONE);
            assertThat((Object) ((NonEmptyMap<?, ?>) record.map).headValue()).isEqualTo(Map.of("x", "y"));
        }
    }

    private static NonEmptyRecord read(String json) throws Exception {
        try (var jsonb = JsonbBuilder.create()) {
            return jsonb.fromJson(json, NonEmptyRecord.class);
        }
    }

    @Nested
    class NonEmptySetTests {

        private final NonEmptySetJsonbAdapter adapter = new NonEmptySetJsonbAdapter();

        @Test
        void roundTripsThroughJsonbHeadFirst() throws Exception {
            var json = "{\"set\":[\"zulu\",\"mike\",\"alpha\",\"kilo\"]}";
            var record = read(json);

            assertThat(record.set.head()).isEqualTo("zulu");
            assertThat(record.set.toSet()).containsExactly("zulu", "mike", "alpha", "kilo");
            try (var jsonb = JsonbBuilder.create()) {
                assertThat(jsonb.toJson(record)).isEqualTo(json);
            }
        }

        @Test
        void repeatedElementsCollapse() throws Exception {
            assertThat(read("{\"set\":[\"b\",\"a\",\"b\"]}").set.toSet()).containsExactly("b", "a");
        }

        @Test
        void emptyArrayFailsThroughJsonb() {
            assertThatThrownBy(() -> read("{\"set\":[]}"))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasRootCauseMessage("Cannot deserialize empty JSON array as NonEmptySet");
        }

        @Test
        void nullElementFailsThroughJsonb() {
            assertThatThrownBy(() -> read("{\"set\":[\"a\",null]}"))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasRootCauseMessage("Cannot deserialize NonEmptySet with a null element");
        }

        @Test
        void singletonAdaptsToOneElement() throws Exception {
            assertThat(adapter.adaptToJson(NonEmptySet.singleton(1))).containsExactly(1);
        }
    }

    @Nested
    class NonEmptyMapTests {

        private final NonEmptyMapJsonbAdapter adapter = new NonEmptyMapJsonbAdapter();

        @Test
        void roundTripsThroughJsonbHeadFirst() throws Exception {
            var json = "{\"map\":{\"zulu\":\"1\",\"mike\":\"2\",\"alpha\":\"3\",\"kilo\":\"4\"}}";
            var record = read(json);

            assertThat(record.map.headKey()).isEqualTo("zulu");
            assertThat(record.map.toMap().keySet()).containsExactly("zulu", "mike", "alpha", "kilo");
            try (var jsonb = JsonbBuilder.create()) {
                assertThat(jsonb.toJson(record)).isEqualTo(json);
            }
        }

        @Test
        void emptyObjectFailsThroughJsonb() {
            assertThatThrownBy(() -> read("{\"map\":{}}"))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasRootCauseMessage("Cannot deserialize empty JSON object as NonEmptyMap");
        }

        @Test
        void nullValueFailsThroughJsonb() {
            assertThatThrownBy(() -> read("{\"map\":{\"a\":\"1\",\"b\":null}}"))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasRootCauseMessage("Cannot deserialize NonEmptyMap with a null value for key 'b'");
        }

        @Test
        void keysAreWrittenAsStrings() throws Exception {
            assertThat(adapter.adaptToJson(NonEmptyMap.singleton(7, true))).containsExactly(Map.entry("7", true));
        }

        @Test
        void keysWithTheSameStringFormFail() {
            var map = NonEmptyMap.<Object, String>of(1, "number", Map.of("1", "text"));
            assertThatThrownBy(() -> adapter.adaptToJson(map))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("'1'");
        }
    }
}
