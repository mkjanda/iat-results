package com.iat.results.dto;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.iat.results.entity.TestResults;

public class ResultResponse {
    private long testId, resultId;
    private String payload;
    private LocalDateTime adminTime;

    public ResultResponse(TestResults testResults) {
        this.testId = testResults.getTestId();
        this.resultId =testResults.getResultId();
        this.payload = testResults.toBase64();
        this.adminTime = testResults.getAdminTime();
    }

    @JsonGetter("testId")
    public long getTestId() {
        return testId;
    }

    @JsonGetter("resultId")
    public long getResultId() {
        return resultId;
    }

    @JsonGetter("payload")
    public String getPayload() {
        return payload;
    }

    @JsonGetter("adminTime")
    public LocalDateTime getAdminTime() {
        return adminTime;
    }
}
