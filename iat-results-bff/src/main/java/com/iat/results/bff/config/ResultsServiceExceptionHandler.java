package com.iat.results.bff.config;

import java.nio.charset.StandardCharsets;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@RestControllerAdvice
public class ResultsServiceExceptionHandler {

	private final JsonMapper jsonMapper;

	public ResultsServiceExceptionHandler(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	@ExceptionHandler(RestClientResponseException.class)
	public ProblemDetail handleDownstreamStatus(RestClientResponseException ex) {
		return readProblem(ex.getResponseBodyAsByteArray(), ex.getStatusCode());
	}

	@ExceptionHandler(RestClientException.class)
	public ProblemDetail handleDownstreamUnavailable(RestClientException ex) {
		ProblemDetail problem = ProblemDetail.forStatusAndDetail(
				HttpStatus.BAD_GATEWAY, "Results service is unavailable");
		problem.setTitle("Bad gateway");
		return problem;
	}

	private ProblemDetail readProblem(byte[] body, HttpStatusCode status) {
		if (body == null || body.length == 0) {
			return ProblemDetail.forStatus(status);
		}
		try {
			ProblemDetail problem = jsonMapper.readValue(body, ProblemDetail.class);
			if (problem.getStatus() == 0) {
				problem.setStatus(status.value());
			}
			return problem;
		}
		catch (JacksonException ex) {
			return ProblemDetail.forStatusAndDetail(status, new String(body, StandardCharsets.UTF_8));
		}
	}

}
