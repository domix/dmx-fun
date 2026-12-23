package dmx.fun.spring.boot.web;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.MethodParameter;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.servlet.mvc.method.annotation.RequestResponseBodyMethodProcessor;

import static org.assertj.core.api.Assertions.assertThat;

class DmxFunWebMvcAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(DmxFunWebMvcAutoConfiguration.class));

    @Test
    void registersPostProcessors_byDefault() {
        runner.run(ctx -> {
            assertThat(ctx).hasBean("optionReturnValueHandlerPostProcessor");
            assertThat(ctx).hasBean("resultReturnValueHandlerPostProcessor");
            assertThat(ctx).hasBean("eitherReturnValueHandlerPostProcessor");
        });
    }

    @Test
    void eitherPostProcessor_disabled_byProperty() {
        runner.withPropertyValues("dmx.fun.mvc.either-handler.enabled=false")
            .run(ctx -> {
                assertThat(ctx).doesNotHaveBean("eitherReturnValueHandlerPostProcessor");
                assertThat(ctx).hasBean("optionReturnValueHandlerPostProcessor");
                assertThat(ctx).hasBean("resultReturnValueHandlerPostProcessor");
            });
    }

    @Test
    void eitherPostProcessor_invalidLeftStatus_failsStartupWithClearMessage() {
        runner.withPropertyValues("dmx.fun.mvc.either-handler.left-status=999").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx).getFailure().rootCause()
                .hasMessageContaining("dmx.fun.mvc.either-handler.left-status");
        });
    }

    @Test
    void eitherPostProcessor_insertsHandlerOnce_beforeBodyProcessor() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("eitherReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var bodyProcessor = new StubBodyProcessor();
            var adapter = new StubAdapter(new ArrayList<>(List.of(bodyProcessor)));

            bpp.postProcessAfterInitialization(adapter, "adapter");
            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(2);
            assertThat(adapter.handlers.get(0)).isInstanceOf(EitherHandlerMethodReturnValueHandler.class);
            assertThat(adapter.handlers.get(1)).isSameAs(bodyProcessor);
        });
    }

    @Test
    void optionPostProcessor_disabled_byProperty() {
        runner.withPropertyValues("dmx.fun.mvc.option-handler.enabled=false")
            .run(ctx -> {
                assertThat(ctx).doesNotHaveBean("optionReturnValueHandlerPostProcessor");
                assertThat(ctx).hasBean("resultReturnValueHandlerPostProcessor");
            });
    }

    @Test
    void resultPostProcessor_disabled_byProperty() {
        runner.withPropertyValues("dmx.fun.mvc.result-handler.enabled=false")
            .run(ctx -> {
                assertThat(ctx).doesNotHaveBean("resultReturnValueHandlerPostProcessor");
                assertThat(ctx).hasBean("optionReturnValueHandlerPostProcessor");
            });
    }

    @Test
    void optionPostProcessor_ignoresNonAdapterBeans() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("optionReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            Object other = "not-an-adapter";
            assertThat(bpp.postProcessAfterInitialization(other, "x")).isSameAs(other);
        });
    }

    @Test
    void resultPostProcessor_ignoresNonAdapterBeans() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("resultReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            Object other = "not-an-adapter";
            assertThat(bpp.postProcessAfterInitialization(other, "x")).isSameAs(other);
        });
    }

    @Test
    void optionPostProcessor_returnsEarly_whenHandlersNull() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("optionReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var adapter = new StubAdapter(null);
            assertThat(bpp.postProcessAfterInitialization(adapter, "adapter")).isSameAs(adapter);
            assertThat(adapter.handlers).isNull();
        });
    }

    @Test
    void resultPostProcessor_returnsEarly_whenHandlersNull() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("resultReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var adapter = new StubAdapter(null);
            assertThat(bpp.postProcessAfterInitialization(adapter, "adapter")).isSameAs(adapter);
            assertThat(adapter.handlers).isNull();
        });
    }

    @Test
    void optionPostProcessor_insertsHandler_atIndex0_beforeBodyProcessor() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("optionReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var bodyProcessor = new StubBodyProcessor();
            var adapter = new StubAdapter(new ArrayList<>(List.of(bodyProcessor)));

            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(2);
            assertThat(adapter.handlers.get(0)).isInstanceOf(OptionHandlerMethodReturnValueHandler.class);
            assertThat(adapter.handlers.get(1)).isSameAs(bodyProcessor);
        });
    }

    @Test
    void resultPostProcessor_insertsHandler_atIndex0_beforeBodyProcessor() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("resultReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var bodyProcessor = new StubBodyProcessor();
            var adapter = new StubAdapter(new ArrayList<>(List.of(bodyProcessor)));

            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(2);
            assertThat(adapter.handlers.get(0)).isInstanceOf(ResultHandlerMethodReturnValueHandler.class);
            assertThat(adapter.handlers.get(1)).isSameAs(bodyProcessor);
        });
    }

    @Test
    void optionPostProcessor_isIdempotent_whenHandlerAlreadyPresent() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("optionReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var bodyProcessor = new StubBodyProcessor();
            var existing = new OptionHandlerMethodReturnValueHandler(bodyProcessor);
            var adapter = new StubAdapter(new ArrayList<>(List.of(existing, bodyProcessor)));

            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(2);
            assertThat(adapter.handlers.getFirst()).isSameAs(existing);
        });
    }

    @Test
    void resultPostProcessor_isIdempotent_whenHandlerAlreadyPresent() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("resultReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var bodyProcessor = new StubBodyProcessor();
            var existing = new ResultHandlerMethodReturnValueHandler(bodyProcessor);
            var adapter = new StubAdapter(new ArrayList<>(List.of(existing, bodyProcessor)));

            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(2);
            assertThat(adapter.handlers.getFirst()).isSameAs(existing);
        });
    }

    @Test
    void optionPostProcessor_skipsInsert_whenNoBodyProcessorFound() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("optionReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var other = new StubHandler();
            var adapter = new StubAdapter(new ArrayList<>(List.of(other)));

            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(1);
            assertThat(adapter.handlers.getFirst()).isSameAs(other);
        });
    }

    @Test
    void resultPostProcessor_skipsInsert_whenNoBodyProcessorFound() {
        runner.run(ctx -> {
            var bpp = ctx.getBean("resultReturnValueHandlerPostProcessor", BeanPostProcessor.class);
            var other = new StubHandler();
            var adapter = new StubAdapter(new ArrayList<>(List.of(other)));

            bpp.postProcessAfterInitialization(adapter, "adapter");

            assertThat(adapter.handlers).hasSize(1);
            assertThat(adapter.handlers.getFirst()).isSameAs(other);
        });
    }

    static class StubAdapter extends RequestMappingHandlerAdapter {
        List<HandlerMethodReturnValueHandler> handlers;

        StubAdapter(List<HandlerMethodReturnValueHandler> handlers) {
            this.handlers = handlers;
        }

        @Override
        public List<HandlerMethodReturnValueHandler> getReturnValueHandlers() {
            return handlers;
        }

        @Override
        public void setReturnValueHandlers(List<HandlerMethodReturnValueHandler> handlers) {
            this.handlers = new ArrayList<>(handlers);
        }
    }

    static class StubBodyProcessor extends RequestResponseBodyMethodProcessor {
        StubBodyProcessor() {
            super(List.of(new StringHttpMessageConverter()));
        }
    }

    static class StubHandler implements HandlerMethodReturnValueHandler {
        @Override
        public boolean supportsReturnType(MethodParameter param) { return false; }

        @Override
        public void handleReturnValue(Object value, MethodParameter param,
                ModelAndViewContainer mav, NativeWebRequest req) {}
    }
}
