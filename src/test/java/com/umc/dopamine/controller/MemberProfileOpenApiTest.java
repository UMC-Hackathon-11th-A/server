package com.umc.dopamine.controller;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:profile_openapi_test;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class MemberProfileOpenApiTest {
    @Autowired private MockMvc mvc;

    @Test
    void describesProfileAndFeaturedTitleRequestsAndResponses() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/members/me'].get.description", containsString("파라미터")))
                .andExpect(jsonPath("$.paths['/api/members/me'].get.responses['401'].description").exists())
                .andExpect(jsonPath("$.paths['/api/members/me/featured-title'].put.requestBody.required").value(true))
                .andExpect(jsonPath("$.paths['/api/members/me/featured-title'].put.responses['403'].description").exists())
                .andExpect(jsonPath("$.paths['/api/members/me/featured-title'].put.responses['404'].description").exists())
                .andExpect(jsonPath("$.components.schemas.FeaturedTitleRequest.properties.titleId.description", containsString("칭호")));
    }
}
