package dmx.fun.spring.boot.modulepath;

import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

/**
 * Loads one auto-configuration in a context of its own and checks that every bean it declares is
 * there. {@link ModulePathAutoConfigurationTest} runs it in a separate JVM.
 *
 * <p>The package does not exist in the {@code dmx.fun.spring.boot} module, so in that JVM this
 * class belongs to the application (the unnamed module) and not to the module under test.
 */
public final class AutoConfigurationLoader {

    private AutoConfigurationLoader() {}

    /**
     * Entry point of the separate JVM.
     *
     * @param args the class name of the auto-configuration to load
     * @throws ClassNotFoundException if the auto-configuration does not exist
     */
    public static void main(String[] args) throws ClassNotFoundException {
        var autoConfiguration = Class.forName(args[0]);
        if (!autoConfiguration.getModule().isNamed()) {
            throw new IllegalStateException(autoConfiguration + " is not on the module path");
        }

        try (var context = new AnnotationConfigApplicationContext(
                ApplicationConfiguration.class, autoConfiguration)) {
            // A condition that does not match skips the bean silently, and the check would be void.
            var missing = beanNames(autoConfiguration).stream()
                .filter(name -> !context.containsBean(name))
                .toList();
            if (!missing.isEmpty()) {
                throw new IllegalStateException(autoConfiguration + " did not register " + missing);
            }
        }
    }

    private static List<String> beanNames(Class<?> autoConfiguration) {
        var names = Stream.concat(Stream.of(autoConfiguration), Arrays.stream(autoConfiguration.getDeclaredClasses()))
            .flatMap(type -> Arrays.stream(type.getDeclaredMethods()))
            .filter(method -> method.isAnnotationPresent(Bean.class))
            .map(method -> method.getName())
            .toList();
        if (names.isEmpty()) {
            throw new IllegalStateException(autoConfiguration + " declares no beans");
        }
        return names;
    }

    /** The beans that the auto-configurations expect from the application. */
    @Configuration
    static class ApplicationConfiguration {

        @Bean
        PlatformTransactionManager transactionManager() {
            return new PlatformTransactionManager() {
                @Override
                public TransactionStatus getTransaction(TransactionDefinition definition) {
                    return new SimpleTransactionStatus();
                }

                @Override
                public void commit(TransactionStatus status) {}

                @Override
                public void rollback(TransactionStatus status) {}
            };
        }

        @Bean
        Tracer tracer() {
            return Tracer.NOOP;
        }

        @Bean
        ObservationRegistry observationRegistry() {
            return ObservationRegistry.create();
        }
    }
}
