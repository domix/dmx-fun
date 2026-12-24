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
import jakarta.json.bind.JsonbConfig;
import jakarta.json.bind.annotation.JsonbTypeAdapter;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/** Uses every adapter through a real {@link Jsonb}, in the ways the guide shows. */
class JsonbUsageTest {

    /** One annotated field per type. */
    public static class Fields {
        @JsonbTypeAdapter(OptionJsonbAdapter.class)
        public Option<String> option;
        @JsonbTypeAdapter(ResultJsonbAdapter.class)
        public Result<String, String> result;
        @JsonbTypeAdapter(TryJsonbAdapter.class)
        public Try<String> attempt;
        @JsonbTypeAdapter(EitherJsonbAdapter.class)
        public Either<String, String> either;
        @JsonbTypeAdapter(ValidatedJsonbAdapter.class)
        public Validated<String, String> validated;
        @JsonbTypeAdapter(Tuple2JsonbAdapter.class)
        public Tuple2<String, String> tuple2;
        @JsonbTypeAdapter(Tuple3JsonbAdapter.class)
        public Tuple3<String, String, String> tuple3;
        @JsonbTypeAdapter(Tuple4JsonbAdapter.class)
        public Tuple4<String, String, String, String> tuple4;
        @JsonbTypeAdapter(NonEmptyListJsonbAdapter.class)
        public NonEmptyList<String> list;
        @JsonbTypeAdapter(NonEmptySetJsonbAdapter.class)
        public NonEmptySet<String> set;
        @JsonbTypeAdapter(NonEmptyMapJsonbAdapter.class)
        public NonEmptyMap<String, String> map;
    }

    static Stream<Arguments> annotatedFields() {
        return Stream.of(
            arguments("{\"option\":{\"value\":\"a\"}}"),
            arguments("{\"option\":{}}"),
            arguments("{\"result\":{\"ok\":\"a\"}}"),
            arguments("{\"result\":{\"err\":\"e\"}}"),
            arguments("{\"attempt\":{\"value\":\"a\"}}"),
            arguments("{\"attempt\":{\"error\":\"boom\"}}"),
            arguments("{\"either\":{\"right\":\"a\"}}"),
            arguments("{\"either\":{\"left\":\"e\"}}"),
            arguments("{\"validated\":{\"valid\":\"a\"}}"),
            arguments("{\"validated\":{\"invalid\":\"e\"}}"),
            arguments("{\"tuple2\":{\"_1\":\"a\",\"_2\":\"b\"}}"),
            arguments("{\"tuple3\":{\"_1\":\"a\",\"_2\":\"b\",\"_3\":\"c\"}}"),
            arguments("{\"tuple4\":{\"_1\":\"a\",\"_2\":\"b\",\"_3\":\"c\",\"_4\":\"d\"}}"),
            arguments("{\"list\":[\"z\",\"a\"]}"),
            arguments("{\"set\":[\"z\",\"a\"]}"),
            arguments("{\"map\":{\"z\":\"1\",\"a\":\"2\"}}")
        );
    }

    @ParameterizedTest
    @MethodSource("annotatedFields")
    void annotatedField_roundTrips(String json) throws Exception {
        try (var jsonb = JsonbBuilder.create()) {
            assertThat(jsonb.toJson(jsonb.fromJson(json, Fields.class))).isEqualTo(json);
        }
    }

    static Stream<Arguments> values() {
        return Stream.of(
            arguments(Option.some("alice"), "{\"value\":\"alice\"}"),
            arguments(Option.none(), "{}"),
            arguments(Result.ok(42), "{\"ok\":42}"),
            arguments(Result.err("e"), "{\"err\":\"e\"}"),
            arguments(Try.success(1), "{\"value\":1}"),
            arguments(Try.failure(new IllegalStateException("boom")), "{\"error\":\"boom\"}"),
            arguments(Either.right(1), "{\"right\":1}"),
            arguments(Either.left("e"), "{\"left\":\"e\"}"),
            arguments(Validated.valid(1), "{\"valid\":1}"),
            arguments(Validated.invalid("e"), "{\"invalid\":\"e\"}"),
            arguments(new Tuple2<>("a", 1), "{\"_1\":\"a\",\"_2\":1}"),
            arguments(new Tuple3<>("a", 1, true), "{\"_1\":\"a\",\"_2\":1,\"_3\":true}"),
            arguments(new Tuple4<>("a", 1, true, "d"), "{\"_1\":\"a\",\"_2\":1,\"_3\":true,\"_4\":\"d\"}"),
            arguments(NonEmptyList.of("z", List.of("a")), "[\"z\",\"a\"]"),
            arguments(NonEmptySet.singleton("a"), "[\"a\"]"),
            arguments(NonEmptyMap.singleton("a", 1), "{\"a\":1}"),
            arguments(Option.some(Result.ok(NonEmptyList.singleton(1))), "{\"value\":{\"ok\":[1]}}"),
            arguments(List.of(Option.some(1), Option.none()), "[{\"value\":1},{}]")
        );
    }

    @ParameterizedTest
    @MethodSource("values")
    void registeredAdapters_writeValues(Object value, String json) throws Exception {
        try (var jsonb = JsonbBuilder.create(new JsonbConfig().withAdapters(DmxFunJsonbAdapters.all()))) {
            assertThat(jsonb.toJson(value)).isEqualTo(json);
        }
    }

    // Tuples are records, so Yasson writes the same JSON without the adapters. A missing
    // component makes the adapter fail, and its name in the stack trace shows that it was used.
    @ParameterizedTest
    @ValueSource(classes = {Tuple2.class, Tuple3.class, Tuple4.class})
    void registeredAdapters_readTuples(Class<?> type) throws Exception {
        try (var jsonb = JsonbBuilder.create(new JsonbConfig().withAdapters(DmxFunJsonbAdapters.all()))) {
            assertThatThrownBy(() -> jsonb.fromJson("{\"_1\":\"a\"}", type))
                .hasStackTraceContaining(type.getSimpleName() + "JsonbAdapter.adaptFromJson");
        }
    }

    @Test
    void registeredAdapters_readRawClasses() throws Exception {
        try (var jsonb = JsonbBuilder.create(new JsonbConfig().withAdapters(DmxFunJsonbAdapters.all()))) {
            assertThat((Object) jsonb.fromJson("{\"value\":\"a\"}", Option.class)).isEqualTo(Option.some("a"));
            assertThat((Object) jsonb.fromJson("{\"err\":\"e\"}", Result.class)).isEqualTo(Result.err("e"));
            assertThat((Object) jsonb.fromJson("[\"z\",\"a\"]", NonEmptyList.class))
                .isEqualTo(NonEmptyList.of("z", List.of("a")));
        }
    }
}
