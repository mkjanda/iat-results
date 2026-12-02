package com.iat.results.dto;

public class CreateResultRequest implements java.io.Serializable {
    private long resultId, testId;
    private String payload;

    public CreateResultRequest() {  
        this.resultId = -1;
        this.testId = -1;
        this.payload = "";
    }

    public CreateResultRequest(long resultId, long testId, String payload) {
        this.resultId = resultId;
        this.testId = testId;
        this.payload = payload;
    }

    public long getResultId() {
        return resultId;
    }
    
    public String getPayload() {
        return payload;
    }

    public void setResultId(long resultId) {
        this.resultId = resultId;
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
