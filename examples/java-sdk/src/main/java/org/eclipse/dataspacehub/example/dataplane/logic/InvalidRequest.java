package org.eclipse.dataspacehub.example.dataplane.logic;

import jakarta.ws.rs.BadRequestException;
import org.eclipse.dataplane.domain.Result;
import org.eclipse.dataplane.domain.dataflow.DataFlow;

import java.net.URI;

/**
 * Failures caused by invalid signaling input.
 *
 * <p>SDK 1.2.1's {@code ExceptionMapper} returns any JAX-RS {@code WebApplicationException} unchanged but maps every
 * other action failure to HTTP 500, and the mapper cannot be replaced or extended. Actions therefore use the JAX-RS
 * {@link BadRequestException} to signal HTTP 400; other failures (e.g. an unavailable backend) remain HTTP 500.
 */
final class InvalidRequest {

    static final String HTTPS_REQUIRED = "Data address endpoint must use HTTPS";

    private InvalidRequest() {}

    static boolean isHttps(URI endpoint) {
        return "https".equalsIgnoreCase(endpoint.getScheme());
    }

    static Result<DataFlow> badRequest(String message) {
        return Result.failure(new BadRequestException(message));
    }

    static Result<DataFlow> badRequest(String message, Throwable cause) {
        return Result.failure(new BadRequestException(message, cause));
    }

    static boolean hasSupportedProfile(DataFlow dataFlow) {
        return dataFlow.getProfile() != null && (dataFlow.isPull() || dataFlow.isPush());
    }

    static Result<DataFlow> unsupportedProfile(DataFlow dataFlow) {
        return badRequest("Invalid flow type: " + dataFlow.getProfile());
    }
}
