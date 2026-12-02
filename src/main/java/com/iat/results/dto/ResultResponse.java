package com.iat.results.dto;

import java.time.LocalDateTime;

public class ResultResponse {
    private long resultId;
    private String payload;
    private LocalDateTime adminTime;

    public ResultResponse(long resultId, String payload, LocalDateTime adminTime) {
        this.resultId = resultId;
        this.payload = payload;
        this.adminTime = adminTime;
    }
}
