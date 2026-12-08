package com.iat.results.bff;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import com.iat.results.bff.auth.ClientSession;
import com.iat.results.bff.auth.JwtIssuer;
import com.iat.results.bff.dto.LoginRequest;
import com.iat.results.bff.repository.ClientRepository;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

@RestController
public class LoginController {

	private final ClientRepository clients;

	private final JwtIssuer jwtIssuer;

	public LoginController(ClientRepository clients, JwtIssuer jwtIssuer) {
		this.clients = clients;
		this.jwtIssuer = jwtIssuer;
	}

	@PostMapping("/login")
	public ResponseEntity<Void> login(@Valid @RequestBody LoginRequest body, HttpServletRequest request,
			HttpServletResponse response) {
		var client = clients.findActiveByProductKeyAndEmail(body.productKey(), body.email())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Unknown product key or email"));
		ClientSession.store(request, response, jwtIssuer.issue(client.getClientId()));
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/logout")
	public ResponseEntity<Void> logout(HttpServletRequest request, HttpServletResponse response) {
		ClientSession.clear(request, response);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/session")
	public ResponseEntity<Void> session(HttpServletRequest request) {
		if (ClientSession.bearer(request) == null) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
		}
		return ResponseEntity.noContent().build();
	}

}
