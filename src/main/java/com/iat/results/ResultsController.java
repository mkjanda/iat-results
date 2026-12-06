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
        TestResults testResults = repositories.getResultById(resultId);
        if (testResults == null) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        IAT test = repositories.getTestById(testResults.getTestId());
        if (test == null || test.getClientId() != clientId) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
        return ResponseEntity.ok(
                new ResultResponse(testResults));
    }

    @GetMapping("/results")
    public ResponseEntity<List<ResultResponse>> getResults(@RequestParam("testId") Long testId, Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        List<TestResults> testResults = repositories.getTestResultsByTestId(testId);
        if (testResults == null) {
            return ResponseEntity.ok(new ArrayList<ResultResponse>());
        }
        IAT test = repositories.getTestById(testId);
        if (test == null || test.getClientId() != clientId) {
            return ResponseEntity.ok(new ArrayList<ResultResponse>());
        }
        return ResponseEntity.ok(testResults.stream().map(ResultResponse::new).collect(Collectors.toList()));
    }
}
