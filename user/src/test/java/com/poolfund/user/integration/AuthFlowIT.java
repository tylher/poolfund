package com.poolfund.user.integration;

import com.poolfund.user.enums.Role;
import com.poolfund.user.model.User;
import com.poolfund.user.repository.UserRepository;
import com.poolfund.user.service.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.UnsupportedEncodingException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AuthFlowIT extends AbstractIntegrationTest{

    private static final String PASSWORD = "Str0ngP@ss1";

    @Autowired
    MockMvc mockMvc;
    @Autowired
    UserRepository userRepository;
    @Autowired
    JwtService jwtService;
    @Autowired
    JdbcTemplate jdbcTemplate;


    @BeforeEach
    void cleanDatabase(){
        userRepository.deleteAll();
    }

    private ResultActions register(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\",\"fullName\": \"Test User\",\"phoneNumber\": \"+2348000000000\"}"
                        .formatted(email,password))
        );
    }

    private ResultActions login(String email,String password) throws Exception {
        return mockMvc.perform(post("/api/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                            {"email": %s, "password": %s}
                        """.formatted(email,password))
        );
    }

    private static String body(ResultActions result) throws UnsupportedEncodingException {
        return result.andReturn().getResponse().getContentAsString();
    }

    @Test
    void register_createsUser_withHashedPassword() throws Exception {
        register("ada@example.com", PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.userId").isNotEmpty());

        User saved = userRepository.findByEmail("ada@example.com").orElseThrow();
        assertThat(saved.getPasswordHash()).isNotEqualTo(PASSWORD).startsWith("$2");
        assertThat(saved.getRole()).isEqualTo(Role.MEMBER);
        assertThat(saved.getCreatedAt()).isNotNull();
    }
}
