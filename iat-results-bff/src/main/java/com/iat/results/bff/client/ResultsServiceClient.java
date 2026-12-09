package com.iat.results.bff.client;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.service.annotation.GetExchange;
import org.springframework.web.service.annotation.PostExchange;

import com.iat.results.bff.dto.CreateResultRequest;
import com.iat.results.bff.dto.EncryptionKeyResponse;
import com.iat.results.bff.dto.ResultPage;
import com.iat.results.bff.dto.ResultResponse;

public interface ResultsServiceClient {

	@PostExchange("/results")
	ResponseEntity<ResultResponse> createResult(
			@RequestHeader("Authorization") String authorization,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			@RequestBody CreateResultRequest request);

	@GetExchange("/results/{resultId}")
	ResponseEntity<ResultResponse> getResult(
			@RequestHeader("Authorization") String authorization,
			@PathVariable long resultId);

	@GetExchange("/results/encryption-key")
	ResponseEntity<EncryptionKeyResponse> getEncryptionKey(
			@RequestHeader("Authorization") String authorization,
			@RequestParam("testId") long testId);

	@GetExchange("/results")
	ResponseEntity<ResultPage<ResultResponse>> listResults(
			@RequestHeader("Authorization") String authorization,
			@RequestParam("testId") long testId,
			@RequestParam("page") int page,
			@RequestParam("size") int size);

}
