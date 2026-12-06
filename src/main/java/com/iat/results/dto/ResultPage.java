package com.iat.results.dto;

import java.util.List;

public class ResultPage<T> {
    private List<T> content;
    private int page;
    private int size;
    private long totalElements;

    public ResultPage(List<T> content, int page, int size, long totalElements) {
        this.content = content;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
    }

    public List<T> getContent() {
        return content;
    }

    public int getPage() {
        return page;
    }
    
    public int getSize() {
        return size;
    }

    public long getTotalElements() {
        return totalElements;
    }
    
    public void setContent(List<T> content) {
        this.content = content;
    }

    public void setPage(int page) {
        this.page = page;
    }
    
    public void setSize(int size) {
        this.size = size;
    }

    public void setTotalElements(long totalElements) {
        this.totalElements = totalElements;
    }
}
