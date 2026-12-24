package com.edgareldy.springrabbitmqtutorial.integration.support;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Status code and parsed {@code ApiResponse<T>} body of one HTTP call made by
 * {@link HttpApiClient}. The payload type parameter is always {@link JsonNode} here since this
 * module never depends on either service's own DTOs: callers read {@code body().data()} for the
 * payload (itself navigated as a generic {@code JsonNode}) or {@code body().message()} for the
 * error message on a failure response.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public record HttpJsonResponse(int statusCode, ApiResponse<JsonNode> body) {
}
