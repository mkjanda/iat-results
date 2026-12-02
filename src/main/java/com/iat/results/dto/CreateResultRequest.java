package com.iat.results.dto;

public class CreateResultRequest implements java.io.Serializable {
    private long resultId;
    private String payload;

    public CreateResultRequest() {  
        this.resultId = -1;
        this.payload = "";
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
}
