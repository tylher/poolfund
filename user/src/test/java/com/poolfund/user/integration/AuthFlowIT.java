package com.poolfund.user.integration;


import com.jayway.jsonpath.JsonPath;
import com.poolfund.user.enums.Role;
import com.poolfund.user.model.User;
import com.poolfund.user.repository.UserRepository;
import com.poolfund.user.service.JwtService;
import org.apache.http.HttpHeaders;
import org.assertj.core.api.AssertionsForClassTypes;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.io.UnsupportedEncodingException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
                            {"email": "%s", "password": "%s"}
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

    @Test
    void register_duplicateEmail_returns409_andCreatesNoSecondRow() throws Exception {
        register("ada@example.com",PASSWORD).andExpect(status().isCreated());
        register("ada@example.com",PASSWORD).andExpect(status().isConflict());

        assertThat(userRepository.count()).isEqualTo(1);

    }

    @ParameterizedTest(name = "[{index}] invalid {2} is rejected")
    @CsvSource(
            {
                    "not-an-email, Str0ngP@ss1, email",
                    "ada@example.com, short1, password",
                    "ada@example.com, onlyletters, password"
            }
    )
    void register_invalidInput_returns400_withFieldError(String email, String password, String badField) throws Exception {
        register(email, password).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors."+badField).exists());

        assertThat(userRepository.count()).isEqualTo(0);
    }

    @Test
    void register_login_thenCallProtectedEndpoint() throws Exception {
        String userId = JsonPath.read(body(register("ada@example.com",PASSWORD)),"$.userId");

        ResultActions loggedIn = login("ada@example.com",PASSWORD);
        String token = JsonPath.read(body(loggedIn),"$.token");

        assertThat(jwtService.parseAndValidateToken(token).getSubject()).isEqualTo(userId);

        mockMvc.perform(get("/api/users/{userId}",userId).header(HttpHeaders.AUTHORIZATION,"Bearer "+token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("ada@example.com"))
                .andExpect(jsonPath("$.fullName").value("Test User"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }


    @Test
    void login_withWrongPassword_Returns401() throws Exception {
        register("ada@example.com",PASSWORD);

        login("ada@example.com","wrongPassword")
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_withWrongEmail_Returns401() throws Exception {
        register("ada@example.com",PASSWORD);

        login("wrongEmail@example.com",PASSWORD)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withoutToken_returns401() throws Exception {
        mockMvc.perform(get("/api/user/{id}", UUID.randomUUID()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withTokenSignedByAttacker_returns401() throws Exception {
        User user = new User();
        user.setEmail("ada@example.com");
        user.setFullName("Ada");
        user.setPasswordHash("hash");
        user.setRole(Role.MEMBER);
        user.setPhoneNumber("+2348000000000");
        User savedUser = userRepository.saveAndFlush(user);

        String token = new JwtService("attacker-secret-attacker-secret-0123456789!",3_600_000)
                .generateToken(savedUser);
        mockMvc.perform(get("/api/user/{id}",UUID.randomUUID())
                .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isUnauthorized());

    }

    @ParameterizedTest
    @ValueSource(strings = {
            "' OR '1'=='1' --",
            "x'; DROP TABLE users;--",
            "'UNION SELECT password_hash, id FROM users--"
    })
    void findByEmail_treatPayloadsAsPlainText(String payload){
        User user = new User();
        user.setEmail("ada@example.com");
        user.setPhoneNumber("+2348000000000");
        user.setPasswordHash("hash");
        user.setFullName("Ada");
        user.setRole(Role.MEMBER);
        userRepository.saveAndFlush(user);

        AssertionsForClassTypes.assertThat(userRepository.findByEmail(payload)).isEmpty();
        AssertionsForClassTypes.assertThat(userRepository.count()).isEqualTo(1);
    }
}
