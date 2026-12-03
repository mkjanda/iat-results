package com.iat.results.dto;

public class CreateResultRequest implements java.io.Serializable {
    private long testId;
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
