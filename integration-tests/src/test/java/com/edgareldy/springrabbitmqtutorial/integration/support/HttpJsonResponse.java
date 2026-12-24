package com.edgareldy.springrabbitmqtutorial.integration.support;

import com.fasterxml.jackson.databind.JsonNode;

/**
 * Status code and parsed JSON body of one HTTP call made by {@link HttpApiClient}, mirroring
 * the {@code ApiResponse<T>} envelope every controller in this repository returns: {@code body}
 * is the raw envelope, so callers read {@code body.get("data")} for the payload or
 * {@code body.get("message")} for the error message on a failure response.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public record HttpJsonResponse(int statusCode, JsonNode body) {
}
