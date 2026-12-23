package dmx.fun.spring.boot.web;

import dmx.fun.Either;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Objects;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodReturnValueHandler;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Spring MVC {@link HandlerMethodReturnValueHandler} that converts {@link Either} return values
 * into HTTP responses:
 *
 * <ul>
 *   <li>{@link Either.Right} → HTTP 200 with the right value as the body.</li>
 *   <li>{@link Either.Left} → the configured status with the left value as the body.</li>
 * </ul>
 *
 * <p>Only the outer type is unwrapped. An {@code Either} inside another type, such as
 * {@code Result<Either<L, R>, E>}, is serialized by the message converters.
 *
 * <p>{@link DmxFunWebMvcAutoConfiguration} registers this handler with 422 for {@code Left}, or
 * with the status in {@code dmx.fun.mvc.either-handler.left-status}. {@code Either} is neutral, so
 * that status does not have to be an error.
 *
 * <p>Example:
 * <pre>{@code
 * @PostMapping("/enrollments")
 * public Either<Waitlisted, Enrolled> enroll(@RequestBody EnrollmentForm form) {
 *     return service.enroll(form);   // Right → 200, Left → 422 by default
 * }
 * }</pre>
 */
@NullMarked
public final class EitherHandlerMethodReturnValueHandler implements HandlerMethodReturnValueHandler {

    private final HandlerMethodReturnValueHandler delegate;
    private final HttpStatusCode leftStatus;

    /**
     * Creates a handler that unwraps {@link Either} return values and delegates serialization of
     * the unwrapped value to the given handler.
     *
     * @param delegate   the handler that writes the response body, typically a
     *                   {@code RequestResponseBodyMethodProcessor}
     * @param leftStatus the response status for {@link Either.Left}
     */
    public EitherHandlerMethodReturnValueHandler(
            HandlerMethodReturnValueHandler delegate,
            HttpStatusCode leftStatus) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.leftStatus = Objects.requireNonNull(leftStatus, "leftStatus");
    }

    @Override
    public boolean supportsReturnType(MethodParameter returnType) {
        return Either.class.isAssignableFrom(returnType.getParameterType())
            && delegate.supportsReturnType(returnType);
    }

    @Override
    public void handleReturnValue(
            @Nullable Object returnValue,
            MethodParameter returnType,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest) throws Exception {

        switch ((Either<?, ?>) returnValue) {
            case Either.Right<?, ?> right ->
                delegate.handleReturnValue(right.value(), returnType, mavContainer, webRequest);
            case Either.Left<?, ?> left -> {
                setStatus(webRequest, leftStatus.value());
                delegate.handleReturnValue(left.value(), returnType, mavContainer, webRequest);
            }
            case null -> {
                setStatus(webRequest, HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                mavContainer.setRequestHandled(true);
            }
        }
    }

    private static void setStatus(NativeWebRequest webRequest, int status) {
        var response = webRequest.getNativeResponse(HttpServletResponse.class);
        if (response != null) {
            response.setStatus(status);
        }
    }
}
