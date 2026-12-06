package com.iat.results.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;

public class CreateResultRequest implements java.io.Serializable {
    
    @NotNull
    @Positive
    private long testId;

    @NotBlank
    @Size(min=374, message="Payload must be 280 bytes")
    private String payload;

    public CreateResultRequest() {  
        this.testId = -1;
        this.payload = "";
    }

    public CreateResultRequest(long testId, String payload) {
        this.testId = testId;
        this.payload = payload;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public long getTestId() {
        return testId;
    }

    public void setTestId(long testId) {
        this.testId = testId;
    }
}
