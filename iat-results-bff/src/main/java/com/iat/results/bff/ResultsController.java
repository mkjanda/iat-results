package com.iat.results.bff;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iat.results.bff.auth.ClientSession;
import com.iat.results.bff.client.ResultsServiceClient;
import com.iat.results.bff.dto.CreateResultRequest;
import com.iat.results.bff.dto.EncryptionKeyResponse;
import com.iat.results.bff.dto.ResultPage;
import com.iat.results.bff.dto.ResultResponse;

import jakarta.servlet.http.HttpServletRequest;

@RestController
public class ResultsController {

	private final ResultsServiceClient resultsService;

	public ResultsController(ResultsServiceClient resultsService) {
		this.resultsService = resultsService;
	}

	@PostMapping("/results")
	public ResponseEntity<ResultResponse> createResult(
			HttpServletRequest httpRequest,
			@RequestHeader("Idempotency-Key") String idempotencyKey,
			@RequestBody CreateResultRequest request) {
		return forward(resultsService.createResult(requireBearer(httpRequest), idempotencyKey, request));
	}

	@GetMapping("/results/{resultId}")
	public ResponseEntity<ResultResponse> getResult(HttpServletRequest httpRequest, @PathVariable long resultId) {
		return forward(resultsService.getResult(requireBearer(httpRequest), resultId));
	}

	@GetMapping("/results/encryption-key")
	public ResponseEntity<EncryptionKeyResponse> getEncryptionKey(
			HttpServletRequest httpRequest,
			@RequestParam("testId") long testId) {
		return forward(resultsService.getEncryptionKey(requireBearer(httpRequest), testId));
	}

	@GetMapping("/results")
	public ResponseEntity<ResultPage<ResultResponse>> listResults(
			HttpServletRequest httpRequest,
			@RequestParam("testId") long testId,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return forward(resultsService.listResults(requireBearer(httpRequest), testId, page, size));
	}

	private static String requireBearer(HttpServletRequest request) {
		String authorization = ClientSession.bearer(request);
		if (authorization == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		return authorization;
	}

	private static <T> ResponseEntity<T> forward(ResponseEntity<T> downstream) {
		return ResponseEntity.status(downstream.getStatusCode()).body(downstream.getBody());
	}

}
