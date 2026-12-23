package dmx.fun.spring.boot.web;

import java.util.ArrayList;
import java.util.function.Function;
import org.jspecify.annotations.NullMarked;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor;

/**
 * Spring Boot autoconfiguration that registers dmx-fun Spring MVC
 * {@link org.springframework.web.method.support.HandlerMethodReturnValueHandler}s
 * in Spring MVC's {@link RequestMappingHandlerAdapter}.
 *
 * <p>Registers:
 * <ul>
 *   <li>{@link OptionHandlerMethodReturnValueHandler} for {@link dmx.fun.Option}
 *       (some → 200, none → 404), controlled by
 *       {@code dmx.fun.mvc.option-handler.enabled}.</li>
 *   <li>{@link ResultHandlerMethodReturnValueHandler} for {@link dmx.fun.Result},
 *       {@link dmx.fun.Validated}, and {@link dmx.fun.Try}
 *       (success/valid → 200, error/invalid/failure → 500), controlled by
 *       {@code dmx.fun.mvc.result-handler.enabled}.</li>
 *   <li>{@link EitherHandlerMethodReturnValueHandler} for {@link dmx.fun.Either}
 *       (right → 200, left → {@code dmx.fun.mvc.either-handler.left-status}, 422 by default),
 *       controlled by {@code dmx.fun.mvc.either-handler.enabled}.</li>
 * </ul>
 */
@AutoConfiguration(afterName = {
    // Boot 3.x location
    "org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration",
    // Boot 4.x location (moved)
    "org.springframework.boot.web.servlet.autoconfigure.WebMvcAutoConfiguration"
})
@ConditionalOnClass({DispatcherServlet.class, RequestMappingHandlerAdapter.class})
@NullMarked
public class DmxFunWebMvcAutoConfiguration {

    /** Default constructor required for Spring Boot auto-configuration instantiation. */
    public DmxFunWebMvcAutoConfiguration() {}

    @Bean
    @ConditionalOnProperty(name = "dmx.fun.mvc.result-handler.enabled", havingValue = "true", matchIfMissing = true)
    static BeanPostProcessor resultReturnValueHandlerPostProcessor() {
        return insertionPostProcessor(
            ResultHandlerMethodReturnValueHandler.class,
            ResultHandlerMethodReturnValueHandler::new);
    }

    @Bean
    @ConditionalOnProperty(name = "dmx.fun.mvc.option-handler.enabled", havingValue = "true", matchIfMissing = true)
    static BeanPostProcessor optionReturnValueHandlerPostProcessor() {
        return insertionPostProcessor(
            OptionHandlerMethodReturnValueHandler.class,
            OptionHandlerMethodReturnValueHandler::new);
    }

    @Bean
    @ConditionalOnProperty(name = "dmx.fun.mvc.either-handler.enabled", havingValue = "true", matchIfMissing = true)
    static BeanPostProcessor eitherReturnValueHandlerPostProcessor(Environment environment) {
        // Not @Value: Spring creates post-processors before it can resolve placeholders by itself.
        int leftStatus = environment.getProperty("dmx.fun.mvc.either-handler.left-status", Integer.class, 422);
        var resolved = HttpStatus.resolve(leftStatus);
        if (resolved == null) {
            throw new IllegalStateException("Invalid dmx.fun.mvc.either-handler.left-status: " + leftStatus
                + " — must be a valid HTTP status code");
        }
        return insertionPostProcessor(
            EitherHandlerMethodReturnValueHandler.class,
            bodyProcessor -> new EitherHandlerMethodReturnValueHandler(bodyProcessor, resolved));
    }

    private static BeanPostProcessor insertionPostProcessor(
            Class<? extends HandlerMethodReturnValueHandler> guard,
            Function<HandlerMethodReturnValueHandler, HandlerMethodReturnValueHandler> factory) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
                if (!(bean instanceof RequestMappingHandlerAdapter adapter)) {
                    return bean;
                }

                var current = adapter.getReturnValueHandlers();
                if (current == null) {
                    return bean;
                }

                var handlers = new ArrayList<>(current);
                if (handlers.stream().anyMatch(guard::isInstance)) {
                    return bean;
                }

                var bodyProcessor = handlers.stream()
                    .filter(h -> h instanceof RequestResponseBodyMethodProcessor)
                    .findFirst()
                    .orElse(null);
                if (bodyProcessor == null) {
                    return bean;
                }

                handlers.addFirst(factory.apply(bodyProcessor));
                adapter.setReturnValueHandlers(handlers);
                return bean;
            }
        };
    }
}
