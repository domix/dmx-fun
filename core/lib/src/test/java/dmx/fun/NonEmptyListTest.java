package dmx.fun;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NonEmptyListTest {

    // -------------------------------------------------------------------------
    // of()
    // -------------------------------------------------------------------------

    @Test
    void of_shouldCreateListWithHeadAndTail() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.head()).isEqualTo(1);
        assertThat(nel.tail()).containsExactly(2, 3);
        assertThat(nel.size()).isEqualTo(3);
    }

    @Test
    void of_shouldCreateListWithEmptyTail() {
        NonEmptyList<String> nel = NonEmptyList.of("a", List.of());
        assertThat(nel.head()).isEqualTo("a");
        assertThat(nel.tail()).isEmpty();
        assertThat(nel.size()).isEqualTo(1);
    }

    @Test
    void of_shouldThrowNPE_whenHeadIsNull() {
        assertThatThrownBy(() -> NonEmptyList.of(null, List.of(1)))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("head");
    }

    @Test
    void of_shouldThrowNPE_whenTailIsNull() {
        assertThatThrownBy(() -> NonEmptyList.of(1, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("tail");
    }

    @Test
    void of_shouldThrowNPE_whenTailContainsNull() {
        List<Integer> tailWithNull = new java.util.ArrayList<>();
        tailWithNull.add(2);
        tailWithNull.add(null);
        assertThatThrownBy(() -> NonEmptyList.of(1, tailWithNull))
            .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // singleton()
    // -------------------------------------------------------------------------

    @Test
    void singleton_shouldCreateSingleElementList() {
        NonEmptyList<String> nel = NonEmptyList.singleton("only");
        assertThat(nel.head()).isEqualTo("only");
        assertThat(nel.tail()).isEmpty();
        assertThat(nel.size()).isEqualTo(1);
    }

    @Test
    void singleton_shouldThrowNPE_whenElementIsNull() {
        assertThatThrownBy(() -> NonEmptyList.singleton(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("head");
    }

    // -------------------------------------------------------------------------
    // fromList()
    // -------------------------------------------------------------------------

    @Test
    void fromList_shouldReturnSome_forNonEmptyList() {
        Option<NonEmptyList<Integer>> result = NonEmptyList.fromList(List.of(1, 2, 3));
        assertThat(result.isDefined()).isTrue();
        NonEmptyList<Integer> nel = result.get();
        assertThat(nel.head()).isEqualTo(1);
        assertThat(nel.tail()).containsExactly(2, 3);
    }

    @Test
    void fromList_shouldReturnSome_forSingletonList() {
        Option<NonEmptyList<String>> result = NonEmptyList.fromList(List.of("x"));
        assertThat(result.isDefined()).isTrue();
        assertThat(result.get().size()).isEqualTo(1);
    }

    @Test
    void fromList_shouldReturnNone_forEmptyList() {
        Option<NonEmptyList<String>> result = NonEmptyList.fromList(List.of());
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void fromList_shouldThrowNPE_whenListIsNull() {
        assertThatThrownBy(() -> NonEmptyList.fromList(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("list");
    }

    @Test
    void fromList_shouldThrowNPE_whenListContainsNull() {
        List<String> listWithNull = new java.util.ArrayList<>();
        listWithNull.add("a");
        listWithNull.add(null);
        assertThatThrownBy(() -> NonEmptyList.fromList(listWithNull))
            .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // toList()
    // -------------------------------------------------------------------------

    @Test
    void toList_shouldReturnAllElements_inOrder() {
        NonEmptyList<Integer> nel = NonEmptyList.of(10, List.of(20, 30));
        assertThat(nel.toList()).containsExactly(10, 20, 30);
    }

    @Test
    void toList_shouldReturnUnmodifiableList() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThatThrownBy(() -> nel.toList().add(99))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void toList_shouldReturnSingleElement_forSingleton() {
        assertThat(NonEmptyList.singleton("x").toList()).containsExactly("x");
    }

    // -------------------------------------------------------------------------
    // map()
    // -------------------------------------------------------------------------

    @Test
    void map_shouldTransformAllElements() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        NonEmptyList<String> mapped = nel.map(Object::toString);
        assertThat(mapped.toList()).containsExactly("1", "2", "3");
    }

    @Test
    void map_shouldPreserveHeadTailStructure() {
        NonEmptyList<Integer> nel = NonEmptyList.of(5, List.of(10, 15));
        NonEmptyList<Integer> doubled = nel.map(n -> n * 2);
        assertThat(doubled.head()).isEqualTo(10);
        assertThat(doubled.tail()).containsExactly(20, 30);
    }

    @Test
    void map_shouldWorkOnSingleton() {
        NonEmptyList<Integer> nel = NonEmptyList.singleton(7);
        NonEmptyList<Integer> mapped = nel.map(n -> n + 1);
        assertThat(mapped.head()).isEqualTo(8);
        assertThat(mapped.tail()).isEmpty();
    }

    @Test
    void map_shouldThrowNPE_whenMapperIsNull() {
        NonEmptyList<Integer> nel = NonEmptyList.singleton(1);
        assertThatThrownBy(() -> nel.map(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("mapper");
    }

    @Test
    void map_shouldThrowNPE_whenMapperReturnsNull() {
        NonEmptyList<String> nel = NonEmptyList.of("a", List.of("b"));
        assertThatThrownBy(() -> nel.map(s -> null))
            .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // flatMap()
    // -------------------------------------------------------------------------

    @Test
    void flatMap_shouldConcatenateMappedLists_inOrder() {
        var nel = NonEmptyList.of(1, List.of(2, 3)).flatMap(n -> NonEmptyList.of(n, List.of(n * 10)));
        assertThat(nel).isEqualTo(NonEmptyList.of(1, List.of(10, 2, 20, 3, 30)));
    }

    @Test
    void flatMap_shouldWorkOnSingleton() {
        assertThat(NonEmptyList.singleton("a").flatMap(s -> NonEmptyList.singleton(s + "!")))
            .isEqualTo(NonEmptyList.singleton("a!"));
    }

    @Test
    void flatMap_shouldReturnUnmodifiableTail() {
        var tail = NonEmptyList.of(1, List.of(2)).flatMap(NonEmptyList::singleton).tail();
        assertThatThrownBy(() -> tail.add(3)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void flatMap_shouldSatisfyTheMonadLaws() {
        Function<Integer, NonEmptyList<Integer>> f = n -> NonEmptyList.of(n, List.of(n + 1));
        Function<Integer, NonEmptyList<Integer>> g = n -> NonEmptyList.of(n * 2, List.of(n * 3));
        var nel = NonEmptyList.of(1, List.of(5, 9));

        assertThat(NonEmptyList.singleton(7).flatMap(f)).isEqualTo(f.apply(7));
        assertThat(nel.flatMap(NonEmptyList::singleton)).isEqualTo(nel);
        assertThat(nel.flatMap(f).flatMap(g)).isEqualTo(nel.flatMap(n -> f.apply(n).flatMap(g)));
    }

    @Test
    void flatMap_shouldThrowNPE_whenMapperIsNull_orReturnsNull() {
        var nel = NonEmptyList.of(1, List.of(2));
        assertThatThrownBy(() -> nel.flatMap(null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("mapper");
        assertThatThrownBy(() -> nel.flatMap(_ -> null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("mapper");
        assertThatThrownBy(() -> nel.flatMap(n -> n == 1 ? NonEmptyList.singleton(n) : null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("mapper");
    }

    // -------------------------------------------------------------------------
    // filter()
    // -------------------------------------------------------------------------

    @Test
    void filter_shouldKeepMatchingElements_inOrder() {
        assertThat(NonEmptyList.of(1, List.of(2, 3, 4)).filter(n -> n % 2 == 0))
            .isEqualTo(Option.some(NonEmptyList.of(2, List.of(4))));
    }

    @Test
    void filter_shouldKeepDuplicates_andTheHead() {
        assertThat(NonEmptyList.of(1, List.of(2, 1)).filter(n -> n == 1))
            .isEqualTo(Option.some(NonEmptyList.of(1, List.of(1))));
    }

    @Test
    void filter_shouldReturnNone_whenNothingMatches() {
        assertThat(NonEmptyList.of(1, List.of(2)).filter(n -> n > 10)).isEqualTo(Option.none());
    }

    @Test
    void filter_shouldThrowNPE_whenPredicateIsNull() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).filter(null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("predicate");
    }

    // -------------------------------------------------------------------------
    // reduce()
    // -------------------------------------------------------------------------

    @Test
    void reduce_shouldCombineAllElements() {
        assertThat(NonEmptyList.of(1, List.of(2, 3)).reduce(Integer::sum)).isEqualTo(6);
    }

    @Test
    void reduce_shouldFoldLeftToRight() {
        // ((1 - 2) - 3) == -4 proves left-to-right order
        assertThat(NonEmptyList.of(1, List.of(2, 3)).reduce((a, b) -> a - b)).isEqualTo(-4);
    }

    @Test
    void reduce_onSingleton_shouldReturnHead_withoutInvokingAccumulator() {
        NonEmptyList<Integer> nel = NonEmptyList.of(5, List.of());
        assertThat(nel.reduce((a, b) -> {
            throw new AssertionError("accumulator must not be called for a single element");
        })).isEqualTo(5);
    }

    @Test
    void reduce_shouldThrowNPE_whenAccumulatorIsNull() {
        assertThatThrownBy(() -> NonEmptyList.of(1, List.of(2)).reduce(null))
            .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // joinToString()
    // -------------------------------------------------------------------------

    @Test
    void joinToString_noArg_shouldUseCommaSpace() {
        assertThat(NonEmptyList.of("a", List.of("b", "c")).joinToString()).isEqualTo("a, b, c");
    }

    @Test
    void joinToString_withDelimiter_shouldRenderWithValueOf() {
        assertThat(NonEmptyList.of(1, List.of(2, 3)).joinToString("-")).isEqualTo("1-2-3");
    }

    @Test
    void joinToString_singleton_shouldReturnHeadWithoutDelimiter() {
        assertThat(NonEmptyList.of("only", List.of()).joinToString("; ")).isEqualTo("only");
    }

    @Test
    void joinToString_withTransform_shouldRenderEachElement() {
        assertThat(NonEmptyList.of("ab", List.of("cde")).joinToString(",", s -> String.valueOf(s.length())))
            .isEqualTo("2,3");
    }

    @Test
    void joinToString_shouldThrowNPE_whenDelimiterIsNull() {
        assertThatThrownBy(() -> NonEmptyList.of("a", List.of("b")).joinToString(null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void joinToString_shouldThrowNPE_whenTransformIsNull() {
        assertThatThrownBy(() -> NonEmptyList.of("a", List.of("b")).joinToString(",", null))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void joinToString_shouldThrowNPE_whenTransformReturnsNull() {
        assertThatThrownBy(() -> NonEmptyList.of("a", List.of("b")).joinToString(",", s -> null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("transform must not return null");
    }

    // -------------------------------------------------------------------------
    // append()
    // -------------------------------------------------------------------------

    @Test
    void append_shouldAddElementAtEnd() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2));
        NonEmptyList<Integer> result = nel.append(3);
        assertThat(result.toList()).containsExactly(1, 2, 3);
    }

    @Test
    void append_shouldNotMutateOriginal() {
        NonEmptyList<Integer> original = NonEmptyList.of(1, List.of(2));
        original.append(3);
        assertThat(original.size()).isEqualTo(2);
    }

    @Test
    void append_shouldThrowNPE_whenElementIsNull() {
        NonEmptyList<Integer> nel = NonEmptyList.singleton(1);
        assertThatThrownBy(() -> nel.append(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("element");
    }

    // -------------------------------------------------------------------------
    // prepend()
    // -------------------------------------------------------------------------

    @Test
    void prepend_shouldAddElementAtFront() {
        NonEmptyList<Integer> nel = NonEmptyList.of(2, List.of(3));
        NonEmptyList<Integer> result = nel.prepend(1);
        assertThat(result.toList()).containsExactly(1, 2, 3);
    }

    @Test
    void prepend_shouldNotMutateOriginal() {
        NonEmptyList<Integer> original = NonEmptyList.of(2, List.of(3));
        original.prepend(1);
        assertThat(original.size()).isEqualTo(2);
    }

    @Test
    void prepend_shouldThrowNPE_whenElementIsNull() {
        NonEmptyList<Integer> nel = NonEmptyList.singleton(1);
        assertThatThrownBy(() -> nel.prepend(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("element");
    }

    @Test
    void prepend_shouldBecomeNewHead() {
        NonEmptyList<String> nel = NonEmptyList.of("b", List.of("c"));
        NonEmptyList<String> result = nel.prepend("a");
        assertThat(result.head()).isEqualTo("a");
        assertThat(result.tail()).containsExactly("b", "c");
    }

    // -------------------------------------------------------------------------
    // concat()
    // -------------------------------------------------------------------------

    @Test
    void concat_shouldCombineBothLists() {
        NonEmptyList<Integer> a = NonEmptyList.of(1, List.of(2));
        NonEmptyList<Integer> b = NonEmptyList.of(3, List.of(4, 5));
        NonEmptyList<Integer> result = a.concat(b);
        assertThat(result.toList()).containsExactly(1, 2, 3, 4, 5);
    }

    @Test
    void concat_shouldPreserveHeadOfFirst() {
        NonEmptyList<String> a = NonEmptyList.singleton("x");
        NonEmptyList<String> b = NonEmptyList.of("y", List.of("z"));
        assertThat(a.concat(b).head()).isEqualTo("x");
    }

    @Test
    void concat_shouldNotMutateEither() {
        NonEmptyList<Integer> a = NonEmptyList.of(1, List.of(2));
        NonEmptyList<Integer> b = NonEmptyList.of(3, List.of(4));
        a.concat(b);
        assertThat(a.size()).isEqualTo(2);
        assertThat(b.size()).isEqualTo(2);
    }

    @Test
    void concat_shouldThrowNPE_whenOtherIsNull() {
        NonEmptyList<Integer> nel = NonEmptyList.singleton(1);
        assertThatThrownBy(() -> nel.concat(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("other");
    }

    // -------------------------------------------------------------------------
    // toNonEmptySet()
    // -------------------------------------------------------------------------

    @Test
    void toNonEmptySet_shouldContainAllDistinctElements() {
        NonEmptyList<String> nel = NonEmptyList.of("a", List.of("b", "c"));
        NonEmptySet<String> nes = nel.toNonEmptySet();
        assertThat(nes.size()).isEqualTo(3);
        assertThat(nes.head()).isEqualTo("a");
        assertThat(nes.contains("b")).isTrue();
        assertThat(nes.contains("c")).isTrue();
        assertThat(nes).containsExactly("a", "b", "c"); // insertion order preserved
    }

    @Test
    void toNonEmptySet_shouldDeduplicateTailElements() {
        NonEmptyList<String> nel = NonEmptyList.of("a", List.of("b", "a", "b"));
        NonEmptySet<String> nes = nel.toNonEmptySet();
        assertThat(nes.size()).isEqualTo(2);
        assertThat(nes.head()).isEqualTo("a");
        assertThat(nes.contains("b")).isTrue();
        assertThat(nes).containsExactly("a", "b"); // insertion order preserved
    }

    @Test
    void toNonEmptySet_singletonShouldYieldSingletonSet() {
        NonEmptySet<String> nes = NonEmptyList.singleton("x").toNonEmptySet();
        assertThat(nes.size()).isEqualTo(1);
        assertThat(nes.head()).isEqualTo("x");
        assertThat(nes).containsExactly("x");
    }

    // -------------------------------------------------------------------------
    // Iterable
    // -------------------------------------------------------------------------

    @Test
    void iterator_shouldYieldAllElementsInOrder() {
        NonEmptyList<Integer> nel = NonEmptyList.of(10, List.of(20, 30));
        java.util.List<Integer> collected = new java.util.ArrayList<>();
        for (Integer i : nel) {
            collected.add(i);
        }
        assertThat(collected).containsExactly(10, 20, 30);
    }

    // -------------------------------------------------------------------------
    // equals / hashCode / toString
    // -------------------------------------------------------------------------

    @Test
    void equals_shouldBeTrue_forSameContent() {
        NonEmptyList<Integer> a = NonEmptyList.of(1, List.of(2, 3));
        NonEmptyList<Integer> b = NonEmptyList.of(1, List.of(2, 3));
        assertThat(a).isEqualTo(b);
    }

    @Test
    void equals_shouldBeFalse_forDifferentContent() {
        NonEmptyList<Integer> a = NonEmptyList.of(1, List.of(2));
        NonEmptyList<Integer> b = NonEmptyList.of(1, List.of(3));
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void equals_shouldBeFalse_forDifferentSize() {
        NonEmptyList<Integer> a = NonEmptyList.of(1, List.of(2));
        NonEmptyList<Integer> b = NonEmptyList.of(1, List.of(2, 3));
        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void equals_shouldBeTrue_forSameInstance() {
        NonEmptyList<Integer> nel = NonEmptyList.singleton(42);
        assertThat(nel).isEqualTo(nel);
    }

    @Test
    void equals_shouldBeFalse_forNull() {
        assertThat(NonEmptyList.singleton(1)).isNotEqualTo(null);
    }

    @Test
    void equals_shouldBeFalse_forDifferentType() {
        assertThat(NonEmptyList.singleton(1)).isNotEqualTo(List.of(1));
    }

    @Test
    void hashCode_shouldBeConsistent_forEqualLists() {
        NonEmptyList<Integer> a = NonEmptyList.of(1, List.of(2, 3));
        NonEmptyList<Integer> b = NonEmptyList.of(1, List.of(2, 3));
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void toString_shouldMatchListFormat() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.toString()).isEqualTo("[1, 2, 3]");
    }

    // -------------------------------------------------------------------------
    // toNonEmptyList() collector
    // -------------------------------------------------------------------------

    @Test
    void toNonEmptyList_shouldReturnSome_whenStreamIsNonEmpty() {
        Option<NonEmptyList<String>> result = Stream.of("a", "b", "c")
            .collect(NonEmptyList.toNonEmptyList());
        assertThat(result.isDefined()).isTrue();
        assertThat(result.get().toList()).containsExactly("a", "b", "c");
    }

    @Test
    void toNonEmptyList_shouldReturnNone_whenStreamIsEmpty() {
        Option<NonEmptyList<String>> result = Stream.<String>empty()
            .collect(NonEmptyList.toNonEmptyList());
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void toNonEmptyList_shouldBehaveIdenticallyToCollector() {
        Option<NonEmptyList<Integer>> viaCollector =
            Stream.of(1, 2, 3).collect(NonEmptyList.collector());
        Option<NonEmptyList<Integer>> viaAlias =
            Stream.of(1, 2, 3).collect(NonEmptyList.toNonEmptyList());
        assertThat(viaAlias).isEqualTo(viaCollector);
    }

    @Test
    void collector_combiner_invokedByParallelStream() {
        // The combiner lambda is only called when splitting/merging parallel stream segments.
        Option<NonEmptyList<Integer>> result =
            Stream.iterate(1, n -> n + 1).limit(100).parallel()
                .collect(NonEmptyList.collector());
        assertThat(result.isDefined()).isTrue();
        var expected = java.util.stream.IntStream.rangeClosed(1, 100)
            .boxed().collect(java.util.stream.Collectors.toList());
        assertThat(result.get().toList()).containsExactlyElementsOf(expected);
    }

    // -------------------------------------------------------------------------
    // SequencedCollection — getFirst() / getLast() / reversed()
    // -------------------------------------------------------------------------

    @Test
    void getFirst_returnsHead() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.getFirst()).isEqualTo(1);
    }

    @Test
    void getFirst_singleton_returnsSoleElement() {
        assertThat(NonEmptyList.singleton("only").getFirst()).isEqualTo("only");
    }

    @Test
    void getLast_returnsLastTailElement() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.getLast()).isEqualTo(3);
    }

    @Test
    void getLast_singleton_returnsSoleElement() {
        assertThat(NonEmptyList.singleton("only").getLast()).isEqualTo("only");
    }

    @Test
    void reversed_returnsElementsInReverseOrder() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        NonEmptyList<Integer> rev = nel.reversed();
        assertThat(rev.toList()).containsExactly(3, 2, 1);
    }

    @Test
    void reversed_singleton_returnsSameContent() {
        NonEmptyList<String> nel = NonEmptyList.singleton("x");
        assertThat(nel.reversed().toList()).containsExactly("x");
    }

    @Test
    void reversed_doesNotMutateOriginal() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        nel.reversed();
        assertThat(nel.toList()).containsExactly(1, 2, 3);
    }

    // -------------------------------------------------------------------------
    // SequencedCollection — mutating methods throw UnsupportedOperationException
    // -------------------------------------------------------------------------

    @Test
    void addFirst_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).addFirst(0))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void addLast_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).addLast(2))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void removeFirst_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).removeFirst())
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void removeLast_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).removeLast())
            .isInstanceOf(UnsupportedOperationException.class);
    }

    // -------------------------------------------------------------------------
    // Collection — contains / isEmpty / immutable mutations
    // -------------------------------------------------------------------------

    @Test
    void isEmpty_alwaysFalse() {
        assertThat(NonEmptyList.singleton("x").isEmpty()).isFalse();
        assertThat(NonEmptyList.of(1, List.of(2, 3)).isEmpty()).isFalse();
    }

    @Test
    void contains_presentElement_returnsTrue() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.contains(1)).isTrue();
        assertThat(nel.contains(3)).isTrue();
    }

    @Test
    void contains_absentElement_returnsFalse() {
        assertThat(NonEmptyList.of(1, List.of(2)).contains(99)).isFalse();
    }

    @Test
    void add_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).add(2))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void remove_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).remove(Integer.valueOf(1)))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void clear_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).clear())
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void containsAll_shouldReturnTrue_whenAllPresent() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.containsAll(List.of(1, 3))).isTrue();
    }

    @Test
    void containsAll_shouldReturnFalse_whenAnyAbsent() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2));
        assertThat(nel.containsAll(List.of(1, 99))).isFalse();
    }

    @Test
    void toArray_shouldReturnAllElements() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.toArray()).containsExactly(1, 2, 3);
    }

    @Test
    void toArrayTyped_shouldReturnAllElements() {
        NonEmptyList<String> nel = NonEmptyList.of("a", List.of("b", "c"));
        assertThat(nel.toArray(new String[0])).containsExactly("a", "b", "c");
    }

    @Test
    void addAll_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).addAll(List.of(2)))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void removeAll_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).removeAll(List.of(1)))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void retainAll_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).retainAll(List.of(1)))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void removeIf_throwsUnsupported() {
        assertThatThrownBy(() -> NonEmptyList.singleton(1).removeIf(x -> true))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    // -------------------------------------------------------------------------
    // fromOptional()
    // -------------------------------------------------------------------------

    @Test
    void fromOptional_shouldReturnSome_whenPresent() {
        Option<NonEmptyList<String>> result = NonEmptyList.fromOptional(Optional.of("hello"));
        assertThat(result.isDefined()).isTrue();
        assertThat(result.get().head()).isEqualTo("hello");
        assertThat(result.get().size()).isEqualTo(1);
    }

    @Test
    void fromOptional_shouldReturnNone_whenEmpty() {
        Option<NonEmptyList<String>> result = NonEmptyList.fromOptional(Optional.empty());
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void fromOptional_shouldThrowNPE_whenOptionalIsNull() {
        assertThatThrownBy(() -> NonEmptyList.fromOptional(null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("optional");
    }

    // -------------------------------------------------------------------------
    // toStream()
    // -------------------------------------------------------------------------

    @Test
    void toStream_shouldYieldAllElementsInOrder() {
        NonEmptyList<Integer> nel = NonEmptyList.of(1, List.of(2, 3));
        assertThat(nel.toStream().toList()).containsExactly(1, 2, 3);
    }

    @Test
    void toStream_singleton_shouldYieldSingleElement() {
        assertThat(NonEmptyList.singleton("x").toStream().toList()).containsExactly("x");
    }

    // -------------------------------------------------------------------------
    // sequence(NonEmptyList<Option<T>>)
    // -------------------------------------------------------------------------

    @Test
    void sequence_options_allSome_shouldReturnSome() {
        NonEmptyList<Option<Integer>> nel = NonEmptyList.of(
            Option.some(1), List.of(Option.some(2), Option.some(3)));
        Option<NonEmptyList<Integer>> result = NonEmptyList.sequence(nel);
        assertThat(result.isDefined()).isTrue();
        assertThat(result.get().toList()).containsExactly(1, 2, 3);
    }

    @Test
    void sequence_options_withNone_shouldReturnNone() {
        NonEmptyList<Option<Integer>> nel = NonEmptyList.of(
            Option.some(1), List.of(Option.none(), Option.some(3)));
        Option<NonEmptyList<Integer>> result = NonEmptyList.sequence(nel);
        assertThat(result.isEmpty()).isTrue();
    }

    @Test
    void sequence_options_singletonSome_shouldReturnSome() {
        Option<NonEmptyList<String>> result =
            NonEmptyList.sequence(NonEmptyList.singleton(Option.some("x")));
        assertThat(result.isDefined()).isTrue();
        assertThat(result.get().head()).isEqualTo("x");
    }

    @Test
    void sequence_options_singletonNone_shouldReturnNone() {
        Option<NonEmptyList<String>> result =
            NonEmptyList.sequence(NonEmptyList.singleton(Option.<String>none()));
        assertThat(result.isEmpty()).isTrue();
    }

    // -------------------------------------------------------------------------
    // sequenceOption(NonEmptyList<Option<T>>)
    // -------------------------------------------------------------------------

    @Test
    void sequenceOption_allSome_shouldReturnSome() {
        var nel = NonEmptyList.of(Option.some(1), List.of(Option.some(2)));
        assertThat(NonEmptyList.sequenceOption(nel)).isEqualTo(Option.some(NonEmptyList.of(1, List.of(2))));
    }

    @Test
    void sequenceOption_withNone_shouldReturnNone() {
        var nel = NonEmptyList.of(Option.some(1), List.of(Option.<Integer>none()));
        assertThat(NonEmptyList.sequenceOption(nel)).isEqualTo(Option.none());
    }

    @Test
    void sequenceOption_shouldThrowNPE_whenNelIsNull() {
        assertThatThrownBy(() -> NonEmptyList.sequenceOption(null))
            .isInstanceOf(NullPointerException.class).hasMessageContaining("nel");
    }

    // -------------------------------------------------------------------------
    // sequenceTry(NonEmptyList<Try<T>>)
    // -------------------------------------------------------------------------

    @Test
    void sequenceTry_allSuccess_shouldReturnSuccess() {
        NonEmptyList<Try<Integer>> nel = NonEmptyList.of(
            Try.success(1), List.of(Try.success(2), Try.success(3)));
        Try<NonEmptyList<Integer>> result = NonEmptyList.sequenceTry(nel);
        assertThat(result.isSuccess()).isTrue();
        assertThat(result.get().toList()).containsExactly(1, 2, 3);
    }

    @Test
    void sequenceTry_withFailure_shouldReturnFailure() {
        var ex = new RuntimeException("boom");
        NonEmptyList<Try<Integer>> nel = NonEmptyList.of(
            Try.success(1), List.of(Try.failure(ex), Try.success(3)));
        Try<NonEmptyList<Integer>> result = NonEmptyList.sequenceTry(nel);
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getCause()).isSameAs(ex);
    }

    @Test
    void sequenceTry_firstElementFailure_shouldReturnFailure() {
        var ex = new RuntimeException("first fails");
        Try<NonEmptyList<Integer>> result =
            NonEmptyList.sequenceTry(NonEmptyList.singleton(Try.failure(ex)));
        assertThat(result.isFailure()).isTrue();
        assertThat(result.getCause()).isSameAs(ex);
    }

    @Test
    void sequenceTry_shouldThrowNPE_whenNelIsNull() {
        assertThatThrownBy(() -> NonEmptyList.sequenceTry(null))
            .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // sequenceEither(NonEmptyList<Either<E, T>>)
    // -------------------------------------------------------------------------

    @Test
    void sequenceEither_allRight_shouldReturnRight() {
        NonEmptyList<Either<String, Integer>> nel = NonEmptyList.of(
            Either.right(1), List.of(Either.right(2), Either.right(3)));
        Either<String, NonEmptyList<Integer>> result = NonEmptyList.sequenceEither(nel);
        assertThat(result.isRight()).isTrue();
        assertThat(result.getRight().toList()).containsExactly(1, 2, 3);
    }

    @Test
    void sequenceEither_withLeft_shouldReturnLeft() {
        NonEmptyList<Either<String, Integer>> nel = NonEmptyList.of(
            Either.right(1), List.of(Either.left("error"), Either.right(3)));
        Either<String, NonEmptyList<Integer>> result = NonEmptyList.sequenceEither(nel);
        assertThat(result.isLeft()).isTrue();
        assertThat(result.getLeft()).isEqualTo("error");
    }

    @Test
    void sequenceEither_shouldThrowNPE_whenNelIsNull() {
        assertThatThrownBy(() -> NonEmptyList.sequenceEither(null))
            .isInstanceOf(NullPointerException.class);
    }

    // -------------------------------------------------------------------------
    // sequenceResult(NonEmptyList<Result<T, E>>)
    // -------------------------------------------------------------------------

    @Test
    void sequenceResult_allOk_shouldReturnOk() {
        NonEmptyList<Result<Integer, String>> nel = NonEmptyList.of(
            Result.ok(1), List.of(Result.ok(2), Result.ok(3)));
        Result<NonEmptyList<Integer>, String> result = NonEmptyList.sequenceResult(nel);
        assertThat(result.isOk()).isTrue();
        assertThat(result.get().toList()).containsExactly(1, 2, 3);
    }

    @Test
    void sequenceResult_withError_shouldReturnErr() {
        NonEmptyList<Result<Integer, String>> nel = NonEmptyList.of(
            Result.ok(1), List.of(Result.err("bad"), Result.ok(3)));
        Result<NonEmptyList<Integer>, String> result = NonEmptyList.sequenceResult(nel);
        assertThat(result.isError()).isTrue();
        assertThat(result.getError()).isEqualTo("bad");
    }

    @Test
    void sequenceResult_shouldThrowNPE_whenNelIsNull() {
        assertThatThrownBy(() -> NonEmptyList.sequenceResult(null))
            .isInstanceOf(NullPointerException.class);
    }
}
