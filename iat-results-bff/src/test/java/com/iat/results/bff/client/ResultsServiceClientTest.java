package com.iat.results.bff.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.LocalDateTime;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

import com.iat.results.bff.dto.CreateResultRequest;
import com.iat.results.bff.dto.EncryptionKeyResponse;
import com.iat.results.bff.dto.ResultPage;
import com.iat.results.bff.dto.ResultResponse;

class ResultsServiceClientTest {

	private MockRestServiceServer server;

	private ResultsServiceClient client;

	@BeforeEach
	void setUp() {
		RestClient.Builder builder = RestClient.builder().baseUrl("http://results.test");
		server = MockRestServiceServer.bindTo(builder).build();
		client = HttpServiceProxyFactory.builderFor(RestClientAdapter.create(builder.build()))
				.build()
				.createClient(ResultsServiceClient.class);
	}

	@Test
	void createPostsThePayloadAndIdempotencyKey() {
		server.expect(requestTo("http://results.test/results"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header("Authorization", "Bearer token"))
				.andExpect(header("Idempotency-Key", "key-1"))
				.andRespond(withStatus(HttpStatus.CREATED)
						.contentType(MediaType.APPLICATION_JSON)
						.body("""
								{"resultId":42,"testId":1357,"payload":"abc","adminTime":"2026-12-06T16:16:00"}
								"""));

		var response = client.createResult("Bearer token", "key-1", new CreateResultRequest(1357, "abc"));

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
		assertThat(response.getBody()).isEqualTo(
				new ResultResponse(42, 1357, "abc", LocalDateTime.parse("2026-12-06T16:16:00")));
		server.verify();
	}

	@Test
	void getRequestsOneResult() {
		server.expect(requestTo("http://results.test/results/42"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "Bearer token"))
				.andRespond(withSuccess("""
						{"resultId":42,"testId":1357,"payload":"abc","adminTime":"2026-12-06T16:16:00"}
						""", MediaType.APPLICATION_JSON));

		var response = client.getResult("Bearer token", 42);

		assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
		assertThat(response.getBody().resultId()).isEqualTo(42);
		server.verify();
	}

	@Test
	void encryptionKeySendsTheTestId() {
		server.expect(requestTo("http://results.test/results/encryption-key?testId=1357"))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "Bearer token"))
				.andExpect(queryParam("testId", "1357"))
				.andRespond(withSuccess("""
						{"testId":1357,"salt":"c2FsdA==","nonce":"bm9uY2U=","tag":"dGFn","encRsaParams":"Y2lwaGVy"}
						""", MediaType.APPLICATION_JSON));

		var response = client.getEncryptionKey("Bearer token", 1357);

		EncryptionKeyResponse key = response.getBody();
		assertThat(key.testId()).isEqualTo(1357);
		assertThat(key.salt()).isEqualTo("c2FsdA==");
		assertThat(key.encRsaParams()).isEqualTo("Y2lwaGVy");
		server.verify();
	}

	@Test
	void listSendsPagingQuery() {
		server.expect(requestTo(Matchers.containsString("http://results.test/results")))
				.andExpect(method(HttpMethod.GET))
				.andExpect(header("Authorization", "Bearer token"))
				.andExpect(queryParam("testId", "1357"))
				.andExpect(queryParam("page", "1"))
				.andExpect(queryParam("size", "5"))
				.andRespond(withSuccess("""
						{"content":[{"resultId":42,"testId":1357,"payload":"abc","adminTime":"2026-12-06T16:16:00"}],"page":1,"size":5,"totalElements":8}
						""", MediaType.APPLICATION_JSON));

		var response = client.listResults("Bearer token", 1357, 1, 5);

		ResultPage<ResultResponse> page = response.getBody();
		assertThat(page.totalElements()).isEqualTo(8);
		assertThat(page.content()).hasSize(1);
		assertThat(page.content().get(0).resultId()).isEqualTo(42);
		server.verify();
	}

	@Test
	void errorStatusIsThrownForTheCallerToMap() {
		server.expect(requestTo("http://results.test/results/9"))
				.andRespond(withStatus(HttpStatus.NOT_FOUND));

		assertThatThrownBy(() -> client.getResult("Bearer token", 9))
				.isInstanceOf(RestClientResponseException.class)
				.extracting(ex -> ((RestClientResponseException) ex).getStatusCode())
				.isEqualTo(HttpStatus.NOT_FOUND);
		server.verify();
	}

}
