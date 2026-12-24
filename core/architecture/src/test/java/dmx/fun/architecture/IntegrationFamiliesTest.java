package dmx.fun.architecture;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.JavaAnnotation;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import dmx.fun.CheckedSupplier;
import dmx.fun.Resource;
import dmx.fun.Result;
import dmx.fun.Try;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static dmx.fun.architecture.ProductionClasses.PRODUCTION_CLASSES;
import static org.assertj.core.api.Assertions.assertThat;

/** Conventions of each family of integration classes: adapters, wrappers and auto-configurations. */
class IntegrationFamiliesTest {

    private static final String AUTO_CONFIGURATION =
        "org.springframework.boot.autoconfigure.AutoConfiguration";
    private static final String CONDITIONAL_ON_PROPERTY =
        "org.springframework.boot.autoconfigure.condition.ConditionalOnProperty";
    private static final String BEAN = "org.springframework.context.annotation.Bean";

    // ── adapters and serializers ──────────────────────────────────────────────

    @ParameterizedTest
    @CsvSource({
        "jakarta.xml.bind.annotation.adapters.XmlAdapter,        dmx.fun.jakarta.jaxb.DmxFunXmlAdapters",
        "jakarta.json.bind.adapter.JsonbAdapter,                 dmx.fun.jakarta.jaxb.DmxFunJsonbAdapters",
        "com.fasterxml.jackson.databind.ser.std.StdSerializer,   dmx.fun.jackson2.DmxFunSerializers",
        "com.fasterxml.jackson.databind.deser.std.StdDeserializer, dmx.fun.jackson2.DmxFunModule",
        "tools.jackson.databind.ser.std.StdSerializer,           dmx.fun.jackson3.DmxFunSerializers",
        "tools.jackson.databind.deser.std.StdDeserializer,       dmx.fun.jackson3.DmxFunModule"
    })
    void adaptersAndSerializers_areRegistered(String supertype, String registry) {
        classes()
            .that().areAssignableTo(supertype)
            .should(beCreatedBy(registry))
            .because("one that is not registered is never used")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void jacksonModules_supportTheSameTypes() {
        assertThat(serializersIn("dmx.fun.jackson2"))
            .as("both Jackson lines are peers (ADR-024)")
            .isNotEmpty()
            .containsExactlyInAnyOrderElementsOf(serializersIn("dmx.fun.jackson3"));
    }

    // ── Dmx* wrappers ─────────────────────────────────────────────────────────

    @Test
    void wrappers_haveNoPublicConstructors() {
        classes()
            .that(areWrappers())
            .should().haveOnlyPrivateConstructors()
            .because("wrappers are created with of(...)")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void factoriesOfWrappers_areNamedOf() {
        methods()
            .that().areDeclaredInClassesThat(areWrappers())
            .and().arePublic().and().areStatic()
            .and(returnTheirOwnClass())
            .should().haveName("of")
            .because("wrappers are created with of(...)")
            .check(PRODUCTION_CLASSES);
    }

    @Test
    void methodsThatRunASupplier_areNamedAfterWhatTheyReturn() {
        methods()
            .that().areDeclaredInClassesThat(areWrappers())
            .and().arePublic()
            .and(takeACheckedSupplier())
            .should(beNamedAfterTheirReturnType())
            .because("the wrappers follow the same naming: executeTry, recordResult, executeResultTyped")
            .check(PRODUCTION_CLASSES);
    }

    // ── Spring Boot auto-configurations ───────────────────────────────────────

    @Test
    void autoConfigurations_areListedInTheImportsFile() {
        var declared = PRODUCTION_CLASSES.stream()
            .filter(type -> type.isAnnotatedWith(AUTO_CONFIGURATION))
            .map(JavaClass::getName)
            .collect(Collectors.toSet());
        var listed = resources("META-INF/spring/" + AUTO_CONFIGURATION + ".imports")
            .flatMap(String::lines)
            .filter(line -> line.startsWith("dmx.fun."))
            .collect(Collectors.toSet());

        assertThat(listed)
            .as("Spring Boot only loads the auto-configurations in this file")
            .isNotEmpty()
            .containsExactlyInAnyOrderElementsOf(declared);
    }

    @Test
    void autoConfiguredBeans_canBeTurnedOff() {
        methods()
            .that().areAnnotatedWith(BEAN)
            .should(haveADocumentedOptOutProperty())
            .because("every bean can be turned off, and the IDE suggests the property")
            .check(PRODUCTION_CLASSES);
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private static Set<String> serializersIn(String packageName) {
        return PRODUCTION_CLASSES.stream()
            .filter(type -> type.getPackageName().equals(packageName))
            .map(JavaClass::getSimpleName)
            .filter(name -> name.endsWith("Serializer") || name.endsWith("Deserializer"))
            .collect(Collectors.toSet());
    }

    private static ArchCondition<JavaClass> beCreatedBy(String registry) {
        return new ArchCondition<>("be created by " + registry) {
            @Override
            public void check(JavaClass type, ConditionEvents events) {
                var created = type.getConstructorCallsToSelf().stream()
                    .anyMatch(call -> call.getOriginOwner().getName().equals(registry));
                events.add(new SimpleConditionEvent(type, created,
                    type.getDescription() + (created ? " is" : " is not") + " created by " + registry));
            }
        };
    }

    /** The {@code Dmx*} classes, except Spring's aspect, which Spring creates through its constructor. */
    private static DescribedPredicate<JavaClass> areWrappers() {
        return DescribedPredicate.describe(
            "are Dmx* wrappers",
            type -> type.isTopLevelClass()
                && type.getSimpleName().matches("Dmx(?!Fun).*")
                && !type.isAnnotation()
                && !type.getPackageName().equals("dmx.fun.spring"));
    }

    private static DescribedPredicate<JavaMethod> returnTheirOwnClass() {
        return DescribedPredicate.describe(
            "return their own class",
            method -> method.getRawReturnType().equals(method.getOwner()));
    }

    private static DescribedPredicate<JavaMethod> takeACheckedSupplier() {
        return DescribedPredicate.describe(
            "take a CheckedSupplier",
            method -> method.getRawParameterTypes().stream()
                .anyMatch(parameter -> parameter.isEquivalentTo(CheckedSupplier.class)));
    }

    private static ArchCondition<JavaMethod> beNamedAfterTheirReturnType() {
        return new ArchCondition<>("be named *Try or *Result, after their return type") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                var returnType = method.getRawReturnType();
                var matches = returnType.isEquivalentTo(Try.class) && method.getName().endsWith("Try")
                    || returnType.isEquivalentTo(Result.class) && method.getName().matches(".*Result(Typed)?");
                events.add(new SimpleConditionEvent(method, matches,
                    method.getDescription() + " returns " + returnType.getSimpleName()));
            }
        };
    }

    private static ArchCondition<JavaMethod> haveADocumentedOptOutProperty() {
        var metadata = resources("META-INF/additional-spring-configuration-metadata.json")
            .collect(Collectors.joining());
        return new ArchCondition<>("have a documented property that turns them off") {
            @Override
            public void check(JavaMethod method, ConditionEvents events) {
                var property = method.tryGetAnnotationOfType(CONDITIONAL_ON_PROPERTY)
                    .<JavaAnnotation<?>>map(annotation -> annotation)
                    .or(() -> method.getOwner().tryGetAnnotationOfType(CONDITIONAL_ON_PROPERTY))
                    .filter(annotation -> annotation.get("matchIfMissing").equals(Optional.of(true)))
                    .flatMap(annotation -> annotation.get("name"))
                    .map(names -> ((String[]) names)[0])
                    .filter(name -> name.startsWith("dmx.fun.") && name.endsWith(".enabled"));
                var documented = property.filter(name -> metadata.contains('"' + name + '"')).isPresent();
                events.add(new SimpleConditionEvent(method, documented, method.getDescription()
                    + property.map(name -> " uses " + name + (documented ? "" : ", which is not in the metadata"))
                        .orElse(" has no dmx.fun.*.enabled property that is on by default")));
            }
        };
    }

    /** The content of every resource with that name on the class path. */
    private static Stream<String> resources(String name) {
        return IntegrationFamiliesTest.class.getClassLoader().resources(name).map(IntegrationFamiliesTest::read);
    }

    private static String read(URL resource) {
        return Resource.fromAutoCloseable(resource::openStream)
            .use(in -> new String(in.readAllBytes(), StandardCharsets.UTF_8))
            .getOrThrow(IllegalStateException::new);
    }
}
