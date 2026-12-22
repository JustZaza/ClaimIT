package com.claimit;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** One full claim journey plus the access rules, on an in-memory database in MySQL mode. */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:insureflow;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "insureflow.storage-dir=target/test-storage"
})
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class ClaimFlowIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserDetailsService accounts;

    private MockHttpServletRequestBuilder as(String who, MockHttpServletRequestBuilder request) {
        UserDetails details = accounts.loadUserByUsername(who + "@demo.test");
        return request.with(user(details)).with(csrf());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void claimJourneyAndAccessRules() throws Exception {
        String policies = mvc.perform(as("sipho", get("/api/policies/me")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        int policyId = JsonPath.<java.util.List<Integer>>read(policies,
                "$[?(@.policyNumber=='MOT-2001')].id").get(0);

        String body = """
                {"policyId":%d,"type":"MOTOR_ACCIDENT","incidentDate":"%s",
                 "description":"Rear-ended at a traffic light","amount":150000.00}
                """.formatted(policyId, LocalDate.now());

        // Another customer cannot claim against this policy.
        mvc.perform(as("thandi", json(post("/api/claims"), body))).andExpect(status().isNotFound());

        String created = mvc.perform(as("sipho", json(post("/api/claims"), body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.claim.status").value("SUBMITTED"))
                .andReturn().getResponse().getContentAsString();
        int claimId = JsonPath.read(created, "$.claim.id");

        mvc.perform(as("thandi", get("/api/claims/" + claimId))).andExpect(status().isNotFound());
        mvc.perform(as("admin", get("/api/claims/" + claimId))).andExpect(status().isNotFound());
        mvc.perform(as("officer", get("/api/staff/claims/" + claimId))).andExpect(status().isNotFound());
        mvc.perform(as("sipho", get("/api/staff/claims"))).andExpect(status().isForbidden());

        String officers = mvc.perform(as("manager", get("/api/staff/officers")))
                .andReturn().getResponse().getContentAsString();
        int officerId = JsonPath.read(officers, "$[0].id");
        mvc.perform(as("manager", json(patch("/api/staff/claims/" + claimId + "/assign"),
                        "{\"officerId\":" + officerId + "}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.claim.status").value("UNDER_REVIEW"))
                // early in the policy (30) + large amount (20) + no photo (10)
                .andExpect(jsonPath("$.assessments[0].score").value(60))
                .andExpect(jsonPath("$.assessments[0].level").value("HIGH"));

        var fake = new MockMultipartFile("file", "photo.png", "image/png", "not a png".getBytes());
        mvc.perform(as("sipho", multipart("/api/claims/" + claimId + "/documents")
                        .file(fake).param("category", "PHOTO")))
                .andExpect(status().isBadRequest());

        var photo = new MockMultipartFile("file", "photo.png", "image/png",
                new byte[]{(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10});
        mvc.perform(as("sipho", multipart("/api/claims/" + claimId + "/documents")
                        .file(photo).param("category", "PHOTO")))
                .andExpect(status().isCreated());

        mvc.perform(as("officer", post("/api/staff/claims/" + claimId + "/assess-risk")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.score").value(50));

        mvc.perform(as("officer", json(post("/api/staff/claims/" + claimId + "/decision"),
                        "{\"target\":\"ESCALATED\",\"reason\":\"Internal: check timing\"}")))
                .andExpect(status().isOk());
        mvc.perform(as("sipho", get("/api/claims/" + claimId)))
                .andExpect(jsonPath("$.claim.status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.history[*].reason", not(hasItem("Internal: check timing"))))
                .andExpect(jsonPath("$.assessments").doesNotExist());

        String approve = "{\"target\":\"APPROVED\",\"reason\":\"Evidence supports the claim\"}";
        mvc.perform(as("officer", json(post("/api/staff/claims/" + claimId + "/decision"), approve)))
                .andExpect(status().isConflict());
        mvc.perform(as("manager", json(post("/api/staff/claims/" + claimId + "/decision"), approve)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.claim.status").value("APPROVED"));

        mvc.perform(as("manager", get("/api/staff/dashboard")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.byStatus.APPROVED").value(1));
    }

    @Test
    void anonymousAndCsrfAreRefused() throws Exception {
        mvc.perform(get("/api/claims/me")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/auth/register"),
                        "{\"email\":\"new@demo.test\",\"password\":\"long-enough-1\",\"name\":\"New\"}"))
                .andExpect(status().isForbidden());
    }
}
