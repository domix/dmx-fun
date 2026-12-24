package dmx.fun.spring.boot.modulepath;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.context.annotation.ImportCandidates;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Loads every auto-configuration on the module path the way a modular application does, relying
 * only on what {@code module-info.java} opens.
 *
 * <p>The other tests cannot see a missing {@code opens}: they are patched into the module and need
 * {@code --add-opens} for their own {@code @Configuration} classes. Here each auto-configuration
 * is loaded by {@link AutoConfigurationLoader} in a separate JVM without those arguments.
 */
class ModulePathAutoConfigurationTest {

    @TempDir
    Path tempDir;

    static List<String> autoConfigurations() {
        return ImportCandidates
            .load(AutoConfiguration.class, ModulePathAutoConfigurationTest.class.getClassLoader())
            .getCandidates()
            .stream()
            .filter(name -> name.startsWith("dmx.fun."))
            .distinct() // the test JVM sees the resources directory twice
            .toList();
    }

    @Test
    void autoConfigurations_areFound() {
        assertThat(autoConfigurations()).isNotEmpty();
    }

    @ParameterizedTest
    @MethodSource("autoConfigurations")
    void autoConfiguration_loadsOnModulePath_withoutAddOpens(String autoConfiguration) throws Exception {
        var output = tempDir.resolve("output.txt");
        var process = new ProcessBuilder(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "--module-path", System.getProperty("jdk.module.path"),
                "--add-modules", "ALL-MODULE-PATH",
                "--class-path", testClasses().toString(),
                AutoConfigurationLoader.class.getName(),
                autoConfiguration)
            .redirectErrorStream(true)
            .redirectOutput(output.toFile())
            .start();

        try {
            assertThat(process.waitFor(60, TimeUnit.SECONDS))
                .as("finished in time; output: %s", read(output))
                .isTrue();
            assertThat(process.exitValue()).as(() -> read(output)).isZero();
        } finally {
            process.destroyForcibly();
        }
    }

    private static Path testClasses() throws Exception {
        var resource = AutoConfigurationLoader.class.getSimpleName() + ".class";
        var path = Path.of(AutoConfigurationLoader.class.getResource(resource).toURI());
        var depth = AutoConfigurationLoader.class.getName().split("\\.").length;
        for (var i = 0; i < depth; i++) {
            path = path.getParent();
        }
        return path;
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            return "no output: " + e;
        }
    }
}
