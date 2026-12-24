package com.edgareldy.springrabbitmqtutorial.common.security;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;

/**
 * Writes a security rejection (missing/invalid token, access denied) in the
 * same {@code ApiResponse<ProblemDetail>} envelope every other error
 * response uses. Shared by {@link RestAuthenticationEntryPoint} and
 * {@link RestAccessDeniedHandler}, since both fire from the filter chain,
 * before the request ever reaches a {@code @RestControllerAdvice}, which is
 * the only reason this envelope has to be built by hand instead of through
 * {@code BaseExceptionHandler}.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
final class SecurityResponseWriter {

    private SecurityResponseWriter() {
    }

    static void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
            String message, ObjectMapper objectMapper) throws IOException {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(status, message);
        problemDetail.setTitle(status.getReasonPhrase());
        problemDetail.setInstance(URI.create(request.getRequestURI()));
        ApiResponse<ProblemDetail> body = new ApiResponse<>(false, message, problemDetail, Instant.now());
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), body);
    }
}
