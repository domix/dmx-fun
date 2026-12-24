package dmx.fun.http;

import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import org.jspecify.annotations.NullMarked;

/**
 * Typed failure hierarchy for {@link DmxHttpClient}.
 *
 * <p>Use exhaustive {@code switch} (or {@code instanceof} checks) to handle all
 * failure categories without a fallthrough:
 *
 * <pre>{@code
 * switch (error) {
 *     case HttpError.ClientError  e -> log.warn("4xx {}", e.statusCode());
 *     case HttpError.ServerError  e -> log.error("5xx {}", e.statusCode());
 *     case HttpError.Timeout      e -> log.warn("timed out", e.cause());
 *     case HttpError.NetworkFailure e -> log.error("transport failure", e.cause());
 *     case HttpError.DeserializationFailure e -> log.error("unreadable body", e.cause());
 * }
 * }</pre>
 */
@NullMarked
public sealed interface HttpError
        permits HttpError.ClientError, HttpError.ServerError, HttpError.Timeout, HttpError.NetworkFailure,
        HttpError.DeserializationFailure {

    /**
     * 4xx — bad request, unauthorized, not found, etc.
     *
     * @param statusCode the HTTP status code (400–499)
     * @param response   the full HTTP response
     */
    record ClientError(int statusCode, HttpResponse<?> response) implements HttpError {}

    /**
     * 5xx — internal server error, bad gateway, service unavailable, etc.
     *
     * @param statusCode the HTTP status code (500–599)
     * @param response   the full HTTP response
     */
    record ServerError(int statusCode, HttpResponse<?> response) implements HttpError {}

    /**
     * {@link HttpTimeoutException} thrown by the underlying {@code HttpClient}.
     *
     * @param cause the timeout exception
     */
    record Timeout(HttpTimeoutException cause) implements HttpError {}

    /**
     * Transport failure — {@link java.io.IOException}, {@link InterruptedException}, or another
     * error thrown by the underlying {@code HttpClient} before a complete response was received.
     *
     * @param cause the underlying exception
     */
    record NetworkFailure(Throwable cause) implements HttpError {}

    /**
     * The server answered successfully, but the caller-supplied deserializer could not turn the
     * body into a value (for example, malformed JSON). Sending the request again usually does not
     * help, unlike with a {@link NetworkFailure}.
     *
     * @param cause the exception thrown by the deserializer, or a {@link NullPointerException} if
     *              it returned {@code null}
     */
    record DeserializationFailure(Throwable cause) implements HttpError {}
}
