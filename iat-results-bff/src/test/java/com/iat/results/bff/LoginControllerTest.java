package com.iat.results.bff;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.iat.results.bff.auth.ClientSession;
import com.iat.results.bff.entity.Client;
import com.iat.results.bff.repository.ClientRepository;

import jakarta.servlet.http.HttpSession;

@SpringBootTest
@AutoConfigureMockMvc
class LoginControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ClientRepository clients;

	@Value("${spring.security.oauth2.secret}")
	private String secret;

	@Test
	void loginStoresASignedJwtAndReturnsASessionCookie() throws Exception {
		Client client = client("ABCD234567EFGH890123", "Author@Example.com", false, false);

		MvcResult result = mockMvc.perform(post("/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"productKey\":\"ABCD234567EFGH890123\",\"email\":\"author@example.com\"}"))
				.andExpect(status().isNoContent())
				.andExpect(cookie().exists("JSESSIONID"))
				.andExpect(cookie().httpOnly("JSESSIONID", true))
				.andReturn();

		HttpSession session = result.getRequest().getSession(false);
		assertNotNull(session);
		String jwt = (String) session.getAttribute(ClientSession.JWT);
		assertSignedForClient(jwt, client.getClientId());

		mockMvc.perform(get("/session").session((org.springframework.mock.web.MockHttpSession) session))
				.andExpect(status().isNoContent());
	}

	@Test
	void unknownEmailDoesNotCreateASession() throws Exception {
		client("OTHER23456EFGH890123", "author@example.com", false, false);

		MvcResult result = mockMvc.perform(post("/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"productKey\":\"OTHER23456EFGH890123\",\"email\":\"other@example.com\"}"))
				.andExpect(status().isUnauthorized())
				.andReturn();

		assertNull(result.getRequest().getSession(false));
	}

	@Test
	void frozenClientIsRejected() throws Exception {
		client("WXYZ234567EFGH890123", "frozen@example.com", true, false);

		mockMvc.perform(post("/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"productKey\":\"WXYZ234567EFGH890123\",\"email\":\"frozen@example.com\"}"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void lowercaseProductKeyIsRejected() throws Exception {
		mockMvc.perform(post("/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"productKey\":\"abcd234567efgh890123\",\"email\":\"author@example.com\"}"))
				.andExpect(status().isBadRequest());
	}

	@Test
	void logoutClearsTheSession() throws Exception {
		client("LOGOUT234567EFGH8901", "logout@example.com", false, false);

		MvcResult login = mockMvc.perform(post("/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"productKey\":\"LOGOUT234567EFGH8901\",\"email\":\"logout@example.com\"}"))
				.andExpect(status().isNoContent())
				.andReturn();

		mockMvc.perform(post("/logout").session((org.springframework.mock.web.MockHttpSession) login.getRequest().getSession()))
				.andExpect(status().isNoContent());

		mockMvc.perform(get("/session").session((org.springframework.mock.web.MockHttpSession) login.getRequest().getSession()))
				.andExpect(status().isUnauthorized());
	}

	private Client client(String productKey, String email, boolean frozen, boolean deleted) {
		Client client = new Client();
		client.setProductKey(productKey);
		client.setEmail(email);
		client.setFrozen(frozen);
		client.setDeleted(deleted);
		return clients.save(client);
	}

	private void assertSignedForClient(String jwt, long clientId) throws Exception {
		String[] parts = jwt.split("\\.");
		assertEquals(3, parts.length);
		String json = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
		assertTrue(json.contains("\"client_id\":" + clientId));
		Mac mac = Mac.getInstance("HmacSHA256");
		mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
		String signature = Base64.getUrlEncoder().withoutPadding()
				.encodeToString(mac.doFinal((parts[0] + "." + parts[1]).getBytes(StandardCharsets.UTF_8)));
		assertEquals(signature, parts[2]);
	}

}
