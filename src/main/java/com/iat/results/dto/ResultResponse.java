package com.iat.results.dto;

import java.time.LocalDateTime;
import com.fasterxml.jackson.annotation.JsonGetter;

public class ResultResponse {
    private long resultId;
    private String payload;
    private LocalDateTime adminTime;

    public ResultResponse(long resultId, String payload, LocalDateTime adminTime) {
        this.resultId = resultId;
        this.payload = payload;
        this.adminTime = adminTime;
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
