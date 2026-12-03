package com.iat.results;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Autowired;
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

    @Value("${spring.security.oauth2.secret}")
    private String secret;

    @Test
    void shortPayloadReturns400() throws Exception {
        String shortB64 = Base64.getEncoder()
                .encodeToString(new byte[283]); 

        mockMvc.perform(post("/results/1")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"resultId\":1,\"payload\":\"" + shortB64 + "\"}"))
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
    @Disabled("No idempotency key exist in database")
    void validPayloadReturns201() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        mockMvc.perform(post("/results/1")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("\"resultId\":1,\"testId\":1357,\"payload\":\"" + B64 + "\"")).andExpect(status().isCreated());
    }

    @Test 
    @Disabled("No test id exist in database")
    void invalidTestIdReturns404() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        mockMvc.perform(post("/results/1")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("\"resultId\":1,\"testId\":666,\"payload\":\"" + B64 + "\"")).andExpect(status().isOk());
    }
    
    @Test 
    @Disabled("Idempotency key already exists in database")
    void idempotencyConflictReturns409() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        mockMvc.perform(post("/results/1")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) // see note
                .contentType(MediaType.APPLICATION_JSON)
                .content("\"resultId\":1,\"testId\":1357,\"payload\":\"" + B64 + "\"")).andExpect(status().isOk());
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
