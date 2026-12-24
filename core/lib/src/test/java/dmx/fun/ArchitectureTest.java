package dmx.fun;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.nio.file.Path;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.core.domain.JavaModifier.FINAL;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;

/**
 * Conventions of {@code dmx.fun} that the compiler does not enforce.
 *
 * <p>Reads the compiled production classes from the build output, as {@link ModuleTest} does:
 * test classes share the {@code dmx.fun} package, so importing by package would include them.
 *
 * <p>What the module requires and exports is checked in {@link ModuleTest}.
 */
class ArchitectureTest {

    // Gradle's test working directory is the subproject root (core/lib/)
    private static final JavaClasses PRODUCTION_CLASSES =
        new ClassFileImporter().importPath(Path.of("build/classes/java/main"));

    /** Fields that keep a value computed on demand. Everything else is set once, on construction. */
    private static final Set<String> MEMOIZED_FIELDS = Set.of(
        "dmx.fun.Lazy.state",
        "dmx.fun.NonEmptyMap.cachedMap",
        "dmx.fun.NonEmptySet.cachedSet"
    );

    @Test
    void publicTopLevelTypes_areNullMarked() {
        classes()
            .that().areTopLevelClasses().and().arePublic()
            .should().beAnnotatedWith(NullMarked.class)
            .because("nullness is part of the public API and is declared type by type")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void publicInterfaces_areSealedOrFunctional() {
        classes()
            .that().areInterfaces().and().arePublic()
            .should(beSealed())
            .orShould().beAnnotatedWith(FunctionalInterface.class)
            .because("a type with variants is closed (ADR-003), and any other interface is a function")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void variantsOfSealedInterfaces_areRecords() {
        classes()
            .that(areVariantsOfASealedInterface())
            .should().beRecords()
            .because("variants are records (ADR-003)")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void publicClasses_areFinal() {
        classes()
            .that().areNotInterfaces().and().arePublic()
            .should().haveModifier(FINAL)
            .because("the types are not designed to be extended")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void fieldsOfPublicClasses_areFinal() {
        fields()
            .that().areDeclaredInClassesThat().arePublic()
            .and(areNotMemoized())
            .should().beFinal()
            .because("the types are immutable")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void helperTypes_areNotPublic() {
        classes()
            .that().belongToAnyOf(Containers.class, Bicontainer.class)
            .should().notBePublic()
            .because("they are implementation details")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void publicTypes_areInTheExportedPackage() {
        classes()
            .that().arePublic()
            .should().resideInAPackage("dmx.fun")
            .because("it is the only package the module exports")
            .check(PRODUCTION_CLASSES);
    }

    // ArchUnit does not model sealed types, so these two ask the loaded class.

    private static ArchCondition<JavaClass> beSealed() {
        return new ArchCondition<>("be sealed") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                var sealed = type.reflect().isSealed();
                events.add(new SimpleConditionEvent(
                    type, sealed, type.getDescription() + (sealed ? " is sealed" : " is not sealed")));
            }
        };
    }

    private static DescribedPredicate<JavaClass> areVariantsOfASealedInterface() {
        return DescribedPredicate.describe(
            "are variants of a sealed interface",
            type -> type.getRawInterfaces().stream().anyMatch(parent -> parent.reflect().isSealed()));
    }

    private static DescribedPredicate<JavaField> areNotMemoized() {
        return DescribedPredicate.describe(
            "are not memoized values",
            field -> !MEMOIZED_FIELDS.contains(field.getFullName()));
    }
}
