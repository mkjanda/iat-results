package com.iat.results.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Autowired;
import com.iat.results.entity.TestResults;
import java.util.UUID;
import com.iat.results.exception.IdempotencyConflictException;
import com.iat.results.exception.ForbiddenException;

@SpringBootTest
@Transactional
class RepositoriesTest {
    private static final Long TEST_ID = 1357L;
    private static final long CLIENT_ID = 1L;

    @Autowired
    private Repositories repositories;

    private String validPayload() {
        return Base64.getEncoder().encodeToString(new byte[TestResults.HEADER_LENGTH]);
    }

    @Test
    void sameKeySameTest_returnsExisting() {
        String idempotencyKey = UUID.randomUUID().toString();
        TestResults testResults = new TestResults();
        testResults.setFromBase64(TEST_ID, validPayload());
        Long id1 = repositories.storeResultPost(idempotencyKey, CLIENT_ID, testResults).getResultId();
        TestResults testResults2 = new TestResults();
        testResults2.setFromBase64(TEST_ID, validPayload());
        Long id2 = repositories.storeResultPost(idempotencyKey, CLIENT_ID, testResults2).getResultId();
        assertEquals(id1, id2);
    }

 

    @Test 
    void sameKeyDifferentTest_throwsConflict() {
        String idempotencyKey = UUID.randomUUID().toString();
        TestResults testResults = new TestResults();
        testResults.setFromBase64(TEST_ID, validPayload());
        repositories.storeResultPost(idempotencyKey, CLIENT_ID, testResults);
        TestResults testResults2 = new TestResults();
        testResults2.setFromBase64(TEST_ID + 1, validPayload());
        assertThrows(IdempotencyConflictException.class, () -> repositories.storeResultPost(idempotencyKey, CLIENT_ID, testResults2));
    }

    @Test
    void wrongClient_throwsForbidden() {
        String idempotencyKey = UUID.randomUUID().toString();
        TestResults testResults = new TestResults();
        testResults.setFromBase64(TEST_ID, validPayload());
        assertThrows(ForbiddenException.class, () -> repositories.storeResultPost(idempotencyKey, CLIENT_ID + 1, testResults));
    }
}