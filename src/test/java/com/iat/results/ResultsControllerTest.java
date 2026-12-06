package com.iat.results;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import jakarta.persistence.EntityManager;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.beans.factory.annotation.Value;
import java.util.UUID;
import org.junit.jupiter.api.Disabled;

@SpringBootTest
@AutoConfigureMockMvc
class ResultsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private EntityManager entityManager;

    @Value("${spring.security.oauth2.secret}")
    private String secret;

    @Test
    void shortPayloadReturns400() throws Exception {
        String shortB64 = Base64.getEncoder()
                .encodeToString(new byte[283]); 

        mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + shortB64 + "\"}"))
                .andExpect(status().isBadRequest());
    }

    private String validJwt() throws Exception {        
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64("{\"client_id\":1,\"sub\":\"test-client\",\"iat\":1700000000,\"exp\":4102444800}");
        String input = header + "." + payload;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        String sig = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));

        return input + "." + sig;
    }


    @Test
    void validPayloadReturns201() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
    }

    @Test 
    void invalidTestIdReturns404() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":0,\"payload\":\"" + B64 + "\"}")).andExpect(status().isNotFound());
    }
    
    @Test 
    void idempotencyConflictReturns409() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        String idempotencyKey = UUID.randomUUID().toString();
        List<Long> testIds = entityManager.createQuery(
                "select test.id from IAT test where test.clientId = 1", Long.class)
                .setMaxResults(2)
                .getResultList();
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":" + testIds.get(0) + ",\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":" + testIds.get(1) + ",\"payload\":\"" + B64 + "\"}")).andExpect(status().isConflict());
    }

    @Test
    void validRepostReturns201() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        String idempotencyKey = UUID.randomUUID().toString();
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
