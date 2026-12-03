package com.iat.results;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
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

@RestController
public class ResultsController {
    @Autowired
    private Repositories repositories;

    @PostMapping("/results/{resultId}")
    public ResponseEntity<ResultResponse> postResults(@RequestHeader("Idempotency-Key") String idempotencyKey,
            @PathVariable long resultId, @RequestBody CreateResultRequest request, Authentication authentication)
            throws Exception {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        boolean keyExists = repositories.keyExists(idempotencyKey, clientId);
        TestResults testResults = null;
        if (keyExists) {
            testResults = repositories.getResultById(resultId);
            return ResponseEntity.ok(
                    new ResultResponse(testResults.getResultId(), testResults.toBase64(), testResults.getAdminTime()));
        } else {
            testResults = new TestResults();
            testResults.setFromBase64(request.getTestId(), request.getPayload());
            testResults = repositories.storeResultPost(idempotencyKey, clientId, testResults);
            return ResponseEntity.status(HttpStatus.CREATED).body(
                    new ResultResponse(testResults.getResultId(), testResults.toBase64(), testResults.getAdminTime()));
        }
    }

}
