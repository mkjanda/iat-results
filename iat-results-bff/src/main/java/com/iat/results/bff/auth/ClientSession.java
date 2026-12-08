package com.iat.results.bff.auth;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

public final class ClientSession {

	public static final String JWT = "jwt";

	private ClientSession() {
	}

	public static void store(HttpServletRequest request, HttpServletResponse response, String jwt) {
		HttpSession session = request.getSession(true);
		request.changeSessionId();
		session.setAttribute(JWT, jwt);
		Cookie cookie = new Cookie("JSESSIONID", session.getId());
		cookie.setHttpOnly(true);
		cookie.setPath("/");
		cookie.setAttribute("SameSite", "Lax");
		response.addCookie(cookie);
	}

	public static void clear(HttpServletRequest request, HttpServletResponse response) {
		HttpSession session = request.getSession(false);
		if (session != null) {
			session.invalidate();
		}
		Cookie cookie = new Cookie("JSESSIONID", "");
		cookie.setHttpOnly(true);
		cookie.setPath("/");
		cookie.setMaxAge(0);
		response.addCookie(cookie);
	}

	public static String bearer(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return null;
		}
		Object value = session.getAttribute(JWT);
		if (value instanceof String token && !token.isBlank()) {
			return "Bearer " + token;
		}
		return null;
	}

}
