package com.iat.results.bff;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.iat.results.bff.client.ResultsServiceClient;
import com.iat.results.bff.dto.CreateResultRequest;
import com.iat.results.bff.dto.ResultPage;
import com.iat.results.bff.dto.ResultResponse;

@SpringBootTest
@AutoConfigureMockMvc
class ResultsControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ResultsServiceClient resultsService;

	@Test
	void createForwardsTheCallAndReturnsCreated() throws Exception {
		ResultResponse created = result(42);
		when(resultsService.createResult(eq("Bearer token"), eq("key-1"), eq(new CreateResultRequest(1357, "payload"))))
				.thenReturn(ResponseEntity.status(HttpStatus.CREATED).body(created));

		mockMvc.perform(post("/results")
				.header("Authorization", "Bearer token")
				.header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"testId\":1357,\"payload\":\"payload\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.resultId").value(42))
				.andExpect(jsonPath("$.testId").value(1357))
				.andExpect(jsonPath("$.payload").value("payload"))
				.andExpect(jsonPath("$.adminTime").value("2026-12-06T16:16:00"));
	}

	@Test
	void missingAuthorizationDoesNotCallTheService() throws Exception {
		mockMvc.perform(post("/results")
				.header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"testId\":1357,\"payload\":\"payload\"}"))
				.andExpect(status().isUnauthorized());

		verifyNoInteractions(resultsService);
	}

	@Test
	void getResultReturnsTheServiceBody() throws Exception {
		when(resultsService.getResult("Bearer token", 42)).thenReturn(ResponseEntity.ok(result(42)));

		mockMvc.perform(get("/results/42").header("Authorization", "Bearer token"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resultId").value(42));
	}

	@Test
	void listResultsUsesPageDefaults() throws Exception {
		when(resultsService.listResults("Bearer token", 1357, 0, 20))
				.thenReturn(ResponseEntity.ok(new ResultPage<>(List.of(result(42)), 0, 20, 1)));

		mockMvc.perform(get("/results").header("Authorization", "Bearer token").param("testId", "1357"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page").value(0))
				.andExpect(jsonPath("$.size").value(20))
				.andExpect(jsonPath("$.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].resultId").value(42));
	}

	@Test
	void downstreamProblemDetailIsReturned() throws Exception {
		byte[] body = """
				{"title":"Idempotency conflict","status":409,"detail":"key reused"}
				""".getBytes(StandardCharsets.UTF_8);
		when(resultsService.createResult(any(), any(), any())).thenThrow(new RestClientResponseException(
				"conflict", 409, "Conflict", null, body, StandardCharsets.UTF_8));

		mockMvc.perform(post("/results")
				.header("Authorization", "Bearer token")
				.header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"testId\":1357,\"payload\":\"payload\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Idempotency conflict"))
				.andExpect(jsonPath("$.detail").value("key reused"));
	}

	@Test
	void downstreamNotFoundWithEmptyBodyReturns404() throws Exception {
		when(resultsService.getResult(any(), eq(9L))).thenThrow(new RestClientResponseException(
				"not found", 404, "Not Found", null, new byte[0], StandardCharsets.UTF_8));

		mockMvc.perform(get("/results/9").header("Authorization", "Bearer token"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void unreachableServiceReturnsBadGateway() throws Exception {
		when(resultsService.getResult(any(), eq(42L))).thenThrow(new RestClientException("connection refused"));

		mockMvc.perform(get("/results/42").header("Authorization", "Bearer token"))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.title").value("Bad gateway"));
	}

	private static ResultResponse result(long resultId) {
		return new ResultResponse(resultId, 1357, "payload", LocalDateTime.parse("2026-12-06T16:16:00"));
	}

}
