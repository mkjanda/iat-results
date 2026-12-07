package com.iat.results.bff.dto;

import java.time.LocalDateTime;

public record ResultResponse(long resultId, long testId, String payload, LocalDateTime adminTime) {
}
