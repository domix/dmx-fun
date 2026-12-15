package dmx.fun;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.nio.file.Path;
import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.Test;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * Conventions of {@code dmx.fun} that the compiler does not enforce.
 *
 * <p>Reads the compiled production classes from the build output, as {@link ModuleTest} does:
 * test classes share the {@code dmx.fun} package, so importing by package would include them.
 */
class ArchitectureTest {

    // Gradle's test working directory is the subproject root (core/lib/)
    private static final JavaClasses PRODUCTION_CLASSES =
        new ClassFileImporter().importPath(Path.of("build/classes/java/main"));

    @Test
    void publicTopLevelTypes_areNullMarked() {
        classes()
            .that().areTopLevelClasses().and().arePublic()
            .should().beAnnotatedWith(NullMarked.class)
            .because("nullness is part of the public API and is declared type by type")
            .check(PRODUCTION_CLASSES);
    }
}
