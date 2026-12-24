package dmx.fun.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import dmx.fun.NonFatal;
import dmx.fun.Try;
import java.lang.module.ModuleDescriptor;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.tngtech.archunit.core.domain.JavaModifier.FINAL;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.codeUnits;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static dmx.fun.architecture.ProductionClasses.PRODUCTION_CLASSES;
import static dmx.fun.architecture.ProductionClasses.moduleOf;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Conventions shared by the dmx-fun modules that the compiler does not enforce. Those of one family
 * of integration classes are in {@link IntegrationFamiliesTest}.
 */
class ArchitectureTest {

    /** Fields that keep a value computed on demand. Everything else is set once, on construction. */
    private static final Set<String> MEMOIZED_FIELDS = Set.of(
        "dmx.fun.Lazy.state",
        "dmx.fun.NonEmptyMap.cachedMap",
        "dmx.fun.NonEmptySet.cachedSet"
    );

    /** Methods that may capture a fatal throwable. */
    private static final Set<String> CAPTURES_WITHOUT_NON_FATAL = Set.of(
        // Never returns the failure: it rethrows it, and its caller handles the interruption.
        "dmx.fun.spring.DmxTransactionalAspect.proceed",
        // Known gap: these return a fatal failure as an ordinary one.
        "dmx.fun.observation.DmxObservation.observeTry",
        "dmx.fun.tracing.DmxTracing.traceTry"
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

    /**
     * The core is left out: {@code Try} captures everything by design, and offers
     * {@code rethrowFatal()} for the borders that must not.
     *
     * <p>The check is per method. ArchUnit does not see what is inside a {@code catch} block, so a
     * method with two of them passes if only one goes through {@code NonFatal}.
     */
    @Test
    void capturesInIntegrationModules_goThroughNonFatal() {
        codeUnits()
            .that().areDeclaredInClassesThat().resideOutsideOfPackage("dmx.fun")
            .and(captureAnyFailure())
            .and(areNotKnownCaptures())
            .should(goThroughNonFatal())
            .because("a fatal error or an interruption must not become an ordinary failure")
            .check(PRODUCTION_CLASSES);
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

    private static DescribedPredicate<JavaCodeUnit> captureAnyFailure() {
        return DescribedPredicate.describe(
            "capture any failure",
            method -> method.getTryCatchBlocks().stream()
                .flatMap(block -> block.getCaughtThrowables().stream())
                .anyMatch(caught -> caught.isEquivalentTo(Throwable.class) || caught.isEquivalentTo(Exception.class))
                || calls(method, Try.class, "of", "run"));
    }

    private static DescribedPredicate<JavaCodeUnit> areNotKnownCaptures() {
        return DescribedPredicate.describe(
            "are not known captures",
            method -> !CAPTURES_WITHOUT_NON_FATAL.contains(method.getOwner().getName() + "." + method.getName()));
    }

    private static ArchCondition<JavaCodeUnit> goThroughNonFatal() {
        return new ArchCondition<>("go through NonFatal") {
            @Override
            public void check(JavaCodeUnit method, ConditionEvents events) {
                var handled = goesThroughNonFatal(method)
                    // or through a helper of its module that does, such as Unchecked.wrap
                    || method.getMethodCallsFromSelf().stream()
                        .filter(call -> call.getTargetOwner().getPackageName().equals(method.getOwner().getPackageName()))
                        .flatMap(call -> call.getTarget().resolveMember().stream())
                        .anyMatch(ArchitectureTest::goesThroughNonFatal);
                events.add(new SimpleConditionEvent(method, handled, method.getDescription()
                    + (handled ? " goes" : " captures any failure but does not go") + " through NonFatal"));
            }
        };
    }

    private static boolean goesThroughNonFatal(JavaCodeUnit method) {
        return calls(method, NonFatal.class, "rethrowIfFatal", "restoreInterruptIfPresent")
            || calls(method, Try.class, "rethrowFatal");
    }

    private static boolean calls(JavaCodeUnit method, Class<?> owner, String... names) {
        return method.getMethodCallsFromSelf().stream()
            .anyMatch(call -> call.getTargetOwner().isEquivalentTo(owner) && List.of(names).contains(call.getName()));
    }

    private static DescribedPredicate<JavaField> areNotMemoized() {
        return DescribedPredicate.describe(
            "are not memoized values",
            field -> !MEMOIZED_FIELDS.contains(field.getFullName()));
    }
}
