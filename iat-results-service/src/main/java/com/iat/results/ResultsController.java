package com.iat.results;

import java.util.List;
import java.util.stream.Collectors;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import com.iat.results.service.Repositories;
import com.iat.results.dto.CreateResultRequest;
import com.iat.results.dto.ResultResponse;
import com.iat.results.entity.TestResults;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import com.iat.results.entity.IAT;
import java.util.ArrayList;
import com.iat.results.dto.ResultPage;
import com.iat.results.dto.EncryptionKeyResponse;

@RestController
public class ResultsController {
    @Autowired
    private Repositories repositories;

    @PostMapping("/results")
    public ResponseEntity<ResultResponse> postResults(@RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody CreateResultRequest request, Authentication authentication)
            throws Exception {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        TestResults testResults = new TestResults();
        testResults.setFromBase64(request.getTestId(), request.getPayload());
        testResults = repositories.storeResultPost(idempotencyKey, clientId, testResults);
        return ResponseEntity.status(HttpStatus.CREATED).body(new ResultResponse(testResults));
    }


    @GetMapping("/results/{resultId}")
    public ResponseEntity<ResultResponse> getResult(@PathVariable long resultId,  Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        TestResults testResults = repositories.getTestResult(resultId, clientId);
        if (testResults == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        IAT test = repositories.getTestById(testResults.getTestId());
        if (test == null || clientId != test.getClientId()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(
                new ResultResponse(testResults));
    }

    @GetMapping("/results/encryption-key")
    public ResponseEntity<EncryptionKeyResponse> getEncryptionKey(@RequestParam("testId") Long testId,
            Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        EncryptionKeyResponse key = repositories.getEncryptionKey(testId, clientId);
        if (key == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(key);
    }

    @GetMapping("/results")
    public ResponseEntity<ResultPage<ResultResponse>> getResults(@RequestParam("testId") Long testId, @RequestParam(name="page", defaultValue="0") int page, 
            @RequestParam(name="size", defaultValue = "20") int size, Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        List<TestResults> testResults = repositories.getTestResults(testId, clientId, page, size);
        if (testResults == null) {
            return ResponseEntity.ok(new ResultPage<ResultResponse>(new ArrayList<ResultResponse>(), page, size, 0));
        }
        IAT test = repositories.getTestById(testId);
        if (test == null || !clientId.equals(test.getClientId())) {
            return ResponseEntity.ok(new ResultPage<ResultResponse>(new ArrayList<ResultResponse>(), page, size, 0));
        }
        return ResponseEntity.ok(new ResultPage<ResultResponse>(testResults.stream().map(ResultResponse::new).collect(Collectors.toList()), 
            page, size, repositories.getTestResultsCount(testId)));
    }
}
