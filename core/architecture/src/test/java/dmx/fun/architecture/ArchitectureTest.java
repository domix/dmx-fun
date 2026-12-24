package dmx.fun.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import dmx.fun.Resource;
import dmx.fun.Tuple2;
import java.lang.module.ModuleDescriptor;
import java.net.URI;
import java.net.URL;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.tngtech.archunit.core.domain.JavaModifier.FINAL;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static org.assertj.core.api.Assertions.assertThat;

/** Conventions of the dmx-fun modules that the compiler does not enforce. */
class ArchitectureTest {

    /** The dmx-fun modules on the class path, by the location of their classes. */
    private static final Map<Location, ModuleDescriptor> MODULES = findModules();

    // Imported by location: importing by package would miss a class in the wrong package.
    private static final JavaClasses PRODUCTION_CLASSES =
        new ClassFileImporter().importLocations(MODULES.keySet());

    /** Fields that keep a value computed on demand. Everything else is set once, on construction. */
    private static final Set<String> MEMOIZED_FIELDS = Set.of(
        "dmx.fun.Lazy.state",
        "dmx.fun.NonEmptyMap.cachedMap",
        "dmx.fun.NonEmptySet.cachedSet"
    );

    // ── every module ──────────────────────────────────────────────────────────

    @Test
    void publicTopLevelTypes_areNullMarked() {
        classes()
            .that().areTopLevelClasses().and().arePublic().and().areNotAnnotations()
            .should().beAnnotatedWith(NullMarked.class)
            .because("nullness is part of the public API and is declared type by type")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void publicInterfaces_areSealedOrFunctional() {
        classes()
            .that().areInterfaces().and().arePublic().and().areNotAnnotations()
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
            // Spring and Quarkus subclass their beans to proxy them.
            .and().resideOutsideOfPackages("dmx.fun.spring", "dmx.fun.spring.boot..", "dmx.fun.quarkus")
            .and(areNotXmlElements())
            // Published as non-final. Closing them would break whoever extends them.
            .and().doNotHaveFullyQualifiedName("dmx.fun.jackson2.DmxFunModule")
            .and().doNotHaveFullyQualifiedName("dmx.fun.jackson3.DmxFunModule")
            .should().haveModifier(FINAL)
            .because("the types are not designed to be extended")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void publicTypes_areInAPackageTheirModuleExports() {
        classes()
            .that().arePublic()
            .should(resideInAPackageTheirModuleExports())
            .because("a public type that is not exported cannot be used")
            .check(PRODUCTION_CLASSES);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "dmx.fun.Bicontainer",
        "dmx.fun.Containers",
        "dmx.fun.quarkus.TxExecutor",
        "dmx.fun.resilience4j.Unchecked",
        "dmx.fun.spring.TxExecutor"
    })
    void helperTypes_areNotPublic(String name) {
        // get() fails if the type no longer exists, so this list cannot go stale.
        assertThat(PRODUCTION_CLASSES.get(name).getModifiers())
            .extracting(Enum::name)
            .doesNotContain("PUBLIC");
    }

    // ── core ──────────────────────────────────────────────────────────────────

    @Test
    void fieldsOfPublicCoreClasses_areFinal() {
        fields()
            .that().areDeclaredInClassesThat().arePublic()
            .and().areDeclaredInClassesThat().resideInAPackage("dmx.fun")
            .and(areNotMemoized())
            .should().beFinal()
            .because("the core types are immutable")
            .check(PRODUCTION_CLASSES);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static Map<Location, ModuleDescriptor> findModules() {
        return ArchitectureTest.class.getClassLoader().resources("module-info.class")
            .map(file -> new Tuple2<>(locationOf(file), readDescriptor(file)))
            .filter(module -> (module._2().name() + ".").startsWith("dmx.fun."))
            .collect(Collectors.toUnmodifiableMap(Tuple2::_1, Tuple2::_2));
    }

    private static Location locationOf(URL moduleInfo) {
        return Location.of(URI.create(moduleInfo.toString().replaceFirst("module-info\\.class$", "")));
    }

    private static ModuleDescriptor readDescriptor(URL moduleInfo) {
        return Resource.fromAutoCloseable(moduleInfo::openStream)
            .use(ModuleDescriptor::read)
            .getOrThrow(IllegalStateException::new);
    }

    private static ModuleDescriptor moduleOf(JavaClass type) {
        var source = type.getSource().orElseThrow().getUri().toString();
        return MODULES.entrySet().stream()
            .filter(module -> source.startsWith(module.getKey().asURI().toString()))
            .findFirst()
            .orElseThrow()
            .getValue();
    }

    private static ArchCondition<JavaClass> resideInAPackageTheirModuleExports() {
        return new ArchCondition<>("reside in a package their module exports") {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                var module = moduleOf(type);
                var exported = module.exports().stream()
                    .anyMatch(export -> export.source().equals(type.getPackageName()));
                events.add(new SimpleConditionEvent(type, exported, "%s is in package %s, which module %s %s".formatted(
                    type.getDescription(), type.getPackageName(), module.name(),
                    exported ? "exports" : "does not export")));
            }
        };
    }

    // ArchUnit does not model sealed types, so these two ask the loaded class. Only dmx-fun
    // interfaces are loaded: the peer dependencies are not on the class path.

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
            type -> type.getRawInterfaces().stream()
                .filter(parent -> PRODUCTION_CLASSES.contain(parent.getName()))
                .anyMatch(parent -> parent.reflect().isSealed()));
    }

    /** JAXB fills these holders through their fields, so they cannot be records either. */
    private static DescribedPredicate<JavaClass> areNotXmlElements() {
        return DescribedPredicate.describe(
            "are not XML elements",
            type -> type.getEnclosingClass()
                .filter(outer -> outer.getSimpleName().endsWith("XmlAdapter"))
                .isEmpty());
    }

    private static DescribedPredicate<JavaField> areNotMemoized() {
        return DescribedPredicate.describe(
            "are not memoized values",
            field -> !MEMOIZED_FIELDS.contains(field.getFullName()));
    }
}
