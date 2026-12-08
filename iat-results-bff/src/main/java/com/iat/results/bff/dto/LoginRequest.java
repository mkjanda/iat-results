package com.iat.results.bff.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record LoginRequest(
		@NotBlank @Pattern(regexp = "[A-Z0-9]{20}", message = "Product key must be 20 uppercase letters or digits") String productKey,
		@NotBlank @Email String email) {
}
