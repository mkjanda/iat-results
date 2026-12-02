package com.iat.results;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.security.core.Authentication;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.http.HttpStatus;
import com.iat.results.service.Repositories;
import com.iat.results.dto.CreateResultRequest;
import com.iat.results.dto.ResultResponse;
import com.iat.results.entity.TestResults;

@RestController
public class ResultsController {
    @Autowired private Repositories repositories;


    @PostMapping("/results")
    public ResponseEntity<ResultResponse> getResults(@RequestHeader("Idempotency-Key") String idempotencyKey, 
        @RequestBody CreateResultRequest request, Authentication authentication) throws Exception {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        Long clientId = jwt.getClaim("client_id");
        boolean keyExists = repositories.keyExists(idempotencyKey, clientId);
        if (keyExists) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        } else {
            repositories.saveKey(idempotencyKey, clientId, request.getResultId());
            TestResults testResults = new TestResults();
            testResults.setFromBase64(request.getResultId(), request.getPayload());
            repositories.mergeResult(testResults);
            return ResponseEntity.ok(new ResultResponse(testResults.getResultId(), testResults.toBase64(), testResults.getAdminTime()));
        }
    }
}


