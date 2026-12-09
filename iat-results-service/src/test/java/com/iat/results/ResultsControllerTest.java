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
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.springframework.http.MediaType;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.web.servlet.MvcResult;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;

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
                .header("Authorization", "Bearer " + validJwt()) 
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

    private String validJwtForClient(Long clientId) throws Exception {
        String header = b64("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = b64("{\"client_id\":" + clientId + ",\"sub\":\"test-client\",\"iat\":1700000000,\"exp\":4102444800}");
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
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
    }

    @Test 
    void invalidTestIdReturns404() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) 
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
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":" + testIds.get(0) + ",\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":" + testIds.get(1) + ",\"payload\":\"" + B64 + "\"}")).andExpect(status().isConflict());
    }

    @Test 
    void postResult_otherClientResult_returns403() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        Long clientId = entityManager.createQuery("select distinct test.clientId from IAT test where test.clientId <> 1", Long.class)
                .setMaxResults(1)
                .getResultList().get(0);
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwtForClient(clientId)) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isForbidden());
    }

    @Test
    void validRepostReturns201() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        String idempotencyKey = UUID.randomUUID().toString();
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
        mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated());
    }


    @Test
    void getResult_ownResult_returns200AndBody() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        String idempotencyKey = UUID.randomUUID().toString();
        MvcResult result = mockMvc.perform(post("/results")
                .header("Idempotency-Key", idempotencyKey)
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated()).andReturn();
        Integer resultId = JsonPath.read(result.getResponse().getContentAsString(), "$.resultId");
         mockMvc.perform(get(String.format("/results/%d", resultId)) 
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.resultId").value(resultId))
                .andExpect(jsonPath("$.payload").value(B64))
                .andExpect(jsonPath("$.testId").value(1357))
                .andExpect(status().isOk());
    }

    @Test
    void getResult_missingId_returns404() throws Exception {
        mockMvc.perform(get("/results/7777777777")
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test 
    void getResult_otherClientResult_returns404() throws Exception {
        Long clientId = entityManager.createQuery(
                "select distinct test.clientId from IAT test where test.clientId <> 1", Long.class)
                .setMaxResults(1)
                .getSingleResult();
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        
        MvcResult result = mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated()).andReturn();
        Integer resultId = JsonPath.read(result.getResponse().getContentAsString(), "$.resultId");


        mockMvc.perform(get(String.format("/results/%d", resultId))
                .header("Authorization", "Bearer " + validJwtForClient(clientId)) 
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound());
    }

    @Test 
    void getResults_ownResults_returns200AndList() throws Exception {
        String B64 = Base64.getEncoder().encodeToString(new byte[284]);
        MvcResult result = mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated()).andReturn();
        Integer resultId1 = JsonPath.read(result.getResponse().getContentAsString(), "$.resultId");
        MvcResult result2 = mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated()).andReturn();
        Integer resultId2 = JsonPath.read(result2.getResponse().getContentAsString(), "$.resultId");
        MvcResult result3 = mockMvc.perform(post("/results")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"testId\":1357,\"payload\":\"" + B64 + "\"}")).andExpect(status().isCreated()).andReturn();
        Integer resultId3 = JsonPath.read(result3.getResponse().getContentAsString(), "$.resultId");
        mockMvc.perform(get("/results")
                .param("testId", "1357")
                .param("size", "1000")
                .header("Authorization", "Bearer " + validJwt())
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId1 + ")].resultId").value(hasItem(resultId1)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId1 + ")].payload").value(hasItem(B64)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId1 + ")].testId").value(hasItem(1357)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId2 + ")].resultId").value(hasItem(resultId2)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId2 + ")].payload").value(hasItem(B64)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId2 + ")].testId").value(hasItem(1357)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId3 + ")].resultId").value(hasItem(resultId3)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId3 + ")].payload").value(hasItem(B64)))
                .andExpect(jsonPath("$.content[?(@.resultId == " + resultId3 + ")].testId").value(hasItem(1357)));
    }

    @Test 
    void getResults_missingOrOtherClientTest_returns200AndEmptyList() throws Exception {
        mockMvc.perform(get("/results")
                .param("testId", "7777777777")
                .header("Authorization", "Bearer " + validJwt()) 
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
        Long clientId = entityManager.createQuery(
                "select distinct test.clientId from IAT test where test.clientId <> 1", Long.class)
                .setMaxResults(1)
                .getSingleResult();
        mockMvc.perform(get("/results")
                .param("testId", "1357")
                .header("Authorization", "Bearer " + validJwtForClient(clientId)) 
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(0))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void getEncryptionKey_ownTest_returnsDecodedEnvelope() throws Exception {
        MvcResult result = mockMvc.perform(get("/results/encryption-key")
                .param("testId", "1357")
                .header("Authorization", "Bearer " + validJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.testId").value(1357))
                .andReturn();
        String body = result.getResponse().getContentAsString();
        assertEquals(16, Base64.getDecoder().decode(JsonPath.read(body, "$.salt").toString()).length);
        assertEquals(12, Base64.getDecoder().decode(JsonPath.read(body, "$.nonce").toString()).length);
        assertEquals(16, Base64.getDecoder().decode(JsonPath.read(body, "$.tag").toString()).length);
        int rsaLength = Base64.getDecoder().decode(JsonPath.read(body, "$.encRsaParams").toString()).length;
        assertTrue(rsaLength > 16);
    }

    @Test
    void getEncryptionKey_otherClient_returns404() throws Exception {
        Long clientId = entityManager.createQuery(
                "select distinct test.clientId from IAT test where test.clientId <> 1", Long.class)
                .setMaxResults(1)
                .getSingleResult();
        mockMvc.perform(get("/results/encryption-key")
                .param("testId", "1357")
                .header("Authorization", "Bearer " + validJwtForClient(clientId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void getEncryptionKey_missingTest_returns404() throws Exception {
        mockMvc.perform(get("/results/encryption-key")
                .param("testId", "7777777777")
                .header("Authorization", "Bearer " + validJwt()))
                .andExpect(status().isNotFound());
    }

    @Test
    void getResults_expandedRows_returnInAscendingIdOrder() throws Exception {
        MvcResult result = mockMvc.perform(get("/results")
                .param("testId", "1351")
                .param("size", "20")
                .header("Authorization", "Bearer " + validJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[0].resultId").value(7468))
                .andExpect(jsonPath("$.content[1].resultId").value(7470))
                .andExpect(jsonPath("$.content[2].resultId").value(7471))
                .andExpect(jsonPath("$.content[3].resultId").value(7473))
                .andReturn();
        String payload = JsonPath.read(result.getResponse().getContentAsString(), "$.content[0].payload");
        assertTrue(Base64.getDecoder().decode(payload).length > 284);
    }

    @Test
    void getResults_ordersByAscendingResultId() throws Exception {
        mockMvc.perform(get("/results")
                .param("testId", "1357")
                .param("size", "5")
                .header("Authorization", "Bearer " + validJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].resultId").value(7477));
    }

    @Test
    void getResult_unauthenticated_returns401() throws Exception {
        mockMvc.perform(get("/results/1357")
                .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized());
    }

    private static String b64(String s) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }
}
