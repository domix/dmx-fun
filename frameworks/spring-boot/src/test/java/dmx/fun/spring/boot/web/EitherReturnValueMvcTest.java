package dmx.fun.spring.boot.web;

import dmx.fun.Either;
import dmx.fun.Result;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/** Requests through MockMvc against controllers that return {@link Either}. */
class EitherReturnValueMvcTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(DmxFunWebMvcAutoConfiguration.class))
        .withUserConfiguration(WebConfig.class);

    @Test
    void right_shouldRespond200_withTheRightValue() {
        assertResponse(runner, "/right", 200, "{\"course\":\"FP-101\"}");
    }

    @Test
    void left_shouldRespond422_withTheLeftValue_byDefault() {
        assertResponse(runner, "/left", 422, "{\"position\":3}");
    }

    @Test
    void left_shouldRespondWithTheConfiguredStatus() {
        var configured = runner.withPropertyValues("dmx.fun.mvc.either-handler.left-status=202");
        assertResponse(configured, "/left", 202, "{\"position\":3}");
        assertResponse(configured, "/right", 200, "{\"course\":\"FP-101\"}");
    }

    @Test
    void responseStatusAnnotation_shouldApplyToRightOnly() {
        assertResponse(runner, "/created/right", 201, "{\"course\":\"FP-101\"}");
        assertResponse(runner, "/created/left", 422, "{\"position\":3}");
    }

    @Test
    void problemDetailOnTheLeft_shouldSetItsOwnStatus() {
        runner.run(ctx -> {
            var response = mockMvc(ctx).perform(get("/problem")).andReturn().getResponse();
            assertThat(response.getStatus()).isEqualTo(409);
            assertThat(response.getContentAsString()).contains("already enrolled");
        });
    }

    @Test
    void nullReturnValue_shouldRespond500_withoutBody() {
        assertResponse(runner, "/null", 500, "");
    }

    @Test
    void supportsReturnType_shouldRequireEither_andTheDelegate() throws Exception {
        var supported = new EitherHandlerMethodReturnValueHandler(new RecordingDelegate(true), HttpStatus.ACCEPTED);
        var unsupported = new EitherHandlerMethodReturnValueHandler(new RecordingDelegate(false), HttpStatus.ACCEPTED);

        assertThat(supported.supportsReturnType(returnTypeOf("right"))).isTrue();
        assertThat(supported.supportsReturnType(returnTypeOf("nested"))).isFalse();
        assertThat(unsupported.supportsReturnType(returnTypeOf("right"))).isFalse();
    }

    @Test
    void eitherInsideResult_shouldReachTheMessageConvertersUnchanged() throws Exception {
        var delegate = new RecordingDelegate(true);
        var response = new MockHttpServletResponse();
        var either = Either.<Waitlisted, Enrolled>left(new Waitlisted(3));

        new ResultHandlerMethodReturnValueHandler(delegate).handleReturnValue(
            Result.ok(either), returnTypeOf("nested"), new ModelAndViewContainer(),
            new ServletWebRequest(new MockHttpServletRequest(), response));

        assertThat(delegate.calls).containsExactly(either);
        assertThat(response.getStatus()).isEqualTo(200);
    }

    private static void assertResponse(WebApplicationContextRunner runner, String path, int status, String body) {
        runner.run(ctx -> {
            var response = mockMvc(ctx).perform(get(path)).andReturn().getResponse();
            assertThat(response.getStatus()).isEqualTo(status);
            assertThat(response.getContentAsString()).isEqualTo(body);
        });
    }

    private static MockMvc mockMvc(WebApplicationContext ctx) {
        return MockMvcBuilders.webAppContextSetup(ctx).build();
    }

    private static MethodParameter returnTypeOf(String method) throws Exception {
        return new MethodParameter(EnrollmentController.class.getDeclaredMethod(method), -1);
    }

    public record Waitlisted(int position) {}

    public record Enrolled(String course) {}

    @Configuration
    @EnableWebMvc
    @Import(EnrollmentController.class)
    static class WebConfig {}

    @RestController
    static class EnrollmentController {

        @GetMapping("/right")
        Either<Waitlisted, Enrolled> right() {
            return Either.right(new Enrolled("FP-101"));
        }

        @GetMapping("/left")
        Either<Waitlisted, Enrolled> left() {
            return Either.left(new Waitlisted(3));
        }

        @GetMapping("/created/right")
        @ResponseStatus(HttpStatus.CREATED)
        Either<Waitlisted, Enrolled> createdRight() {
            return right();
        }

        @GetMapping("/created/left")
        @ResponseStatus(HttpStatus.CREATED)
        Either<Waitlisted, Enrolled> createdLeft() {
            return left();
        }

        @GetMapping("/problem")
        Either<ProblemDetail, Enrolled> problem() {
            return Either.left(ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "already enrolled"));
        }

        @GetMapping("/null")
        Either<Waitlisted, Enrolled> nothing() {
            return null;
        }

        Result<Either<Waitlisted, Enrolled>, String> nested() {
            return Result.ok(left());
        }
    }

    static class RecordingDelegate implements HandlerMethodReturnValueHandler {
        final List<Object> calls = new ArrayList<>();
        private final boolean supportsReturnType;

        RecordingDelegate(boolean supportsReturnType) {
            this.supportsReturnType = supportsReturnType;
        }

        @Override
        public boolean supportsReturnType(MethodParameter returnType) {
            return supportsReturnType;
        }

        @Override
        public void handleReturnValue(Object returnValue, MethodParameter returnType,
                ModelAndViewContainer mavContainer, NativeWebRequest webRequest) {
            calls.add(returnValue);
            mavContainer.setRequestHandled(true);
        }
    }
}
