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
import java.util.Base64;
import java.util.List;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import com.iat.results.bff.auth.ClientSession;
import com.iat.results.bff.client.ResultsServiceClient;
import com.iat.results.bff.dto.CreateResultRequest;
import com.iat.results.bff.dto.EncryptionKeyResponse;
import com.iat.results.bff.dto.ResultPage;
import com.iat.results.bff.dto.ResultResponse;

@SpringBootTest
@AutoConfigureMockMvc
class ResultsControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private ResultsServiceClient resultsService;

	@Value("${spring.security.oauth2.secret}")
    private String secret;


	@Test
	void createForwardsTheCallAndReturnsCreated() throws Exception {
		ResultResponse created = result(42);
		when(resultsService.createResult(eq("Bearer " + validJwt()), eq("key-1"), eq(new CreateResultRequest(1357, "payload"))))
				.thenReturn(ResponseEntity.status(HttpStatus.CREATED).body(created));

		mockMvc.perform(post("/results")
				.session(signedIn())
				.header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"testId\":1357,\"payload\":\"payload\"}"))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.resultId").value(42))
				.andExpect(jsonPath("$.testId").value(1357))
				.andExpect(jsonPath("$.payload").value(Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[280])))
				.andExpect(jsonPath("$.adminTime").value("2026-12-06T16:16:00"));
	}

	@Test
	void missingSessionDoesNotCallTheService() throws Exception {
		mockMvc.perform(post("/results")
				.header("Authorization", "Bearer " + validJwt())
				.header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"testId\":1357,\"payload\":\"payload\"}"))
				.andExpect(status().isUnauthorized());

		verifyNoInteractions(resultsService);
	}

	@Test
	void getResultReturnsTheServiceBody() throws Exception {
		when(resultsService.getResult("Bearer " + validJwt(), 42)).thenReturn(ResponseEntity.ok(result(42)));

		mockMvc.perform(get("/results/42").session(signedIn()))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resultId").value(42));
	}

	@Test
	void getEncryptionKeyForwardsTheCall() throws Exception {
		when(resultsService.getEncryptionKey("Bearer " + validJwt(), 1357))
				.thenReturn(ResponseEntity.ok(new EncryptionKeyResponse(1357, "c2FsdA==", "bm9uY2U=", "dGFn", "Y2lwaGVy")));

		mockMvc.perform(get("/results/encryption-key").session(signedIn()).param("testId", "1357"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.testId").value(1357))
				.andExpect(jsonPath("$.salt").value("c2FsdA=="))
				.andExpect(jsonPath("$.nonce").value("bm9uY2U="))
				.andExpect(jsonPath("$.tag").value("dGFn"))
				.andExpect(jsonPath("$.encRsaParams").value("Y2lwaGVy"));
	}

	@Test
	void getEncryptionKeyWithoutASessionDoesNotCallTheService() throws Exception {
		mockMvc.perform(get("/results/encryption-key").param("testId", "1357"))
				.andExpect(status().isUnauthorized());

		verifyNoInteractions(resultsService);
	}

	@Test
	void listResultsUsesPageDefaults() throws Exception {
		when(resultsService.listResults("Bearer " + validJwt(), 1357, 0, 20))
				.thenReturn(ResponseEntity.ok(new ResultPage<>(List.of(result(42)), 0, 20, 1)));

		mockMvc.perform(get("/results").session(signedIn()).param("testId", "1357"))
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
				.session(signedIn())
				.header("Idempotency-Key", "key-1")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"testId\":1357,\"payload\":\"" + Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[280]) + "\"}"))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.title").value("Idempotency conflict"))
				.andExpect(jsonPath("$.detail").value("key reused"));
	}

	@Test
	void downstreamNotFoundWithEmptyBodyReturns404() throws Exception {
		when(resultsService.getResult(any(), eq(9L))).thenThrow(new RestClientResponseException(
				"not found", 404, "Not Found", null, new byte[0], StandardCharsets.UTF_8));

		mockMvc.perform(get("/results/9").session(signedIn()))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.status").value(404));
	}

	@Test
	void unreachableServiceReturnsBadGateway() throws Exception {
		when(resultsService.getResult(any(), eq(42L))).thenThrow(new RestClientException("connection refused"));

		mockMvc.perform(get("/results/42").session(signedIn()))
				.andExpect(status().isBadGateway())
				.andExpect(jsonPath("$.title").value("Bad gateway"));
	}

	private MockHttpSession signedIn() throws Exception {
		MockHttpSession session = new MockHttpSession();
		session.setAttribute(ClientSession.JWT, validJwt());
		return session;
	}

	private static ResultResponse result(long resultId) {
		return new ResultResponse(resultId, 1357, Base64.getUrlEncoder().withoutPadding().encodeToString(new byte[280]), 
			LocalDateTime.parse("2026-12-06T16:16:00"));
	}

	private String validJwt() throws Exception {        
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64("{\"client_id\":1,\"sub\":\"test-client\",\"iat\":1700000000,\"exp\":4102444800}");
        String input = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));

        return input + "." + sig;
    }

	private static String b64(String s) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(s.getBytes(StandardCharsets.UTF_8));
	}

}
