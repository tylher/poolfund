package com.poolfund.user.controller;

import com.poolfund.user.dto.AuthResponse;
import com.poolfund.user.dto.RegisterDto;
import com.poolfund.user.exception.EmailAlreadyExistException;
import com.poolfund.user.service.JwtService;
import com.poolfund.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.result.MockMvcResultMatchers;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;


@WebMvcTest(value = UserController.class)
@AutoConfigureMockMvc(addFilters = false)
public class UserControllerTest {
    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    UserService userService;

    @MockitoBean
    JdbcTemplate jdbcTemplate;

    @MockitoBean
    JwtService jwtService;

    private static  String registerJson(String email, String password){
        return """
                {"email":"%s", "password":"%s", "fullName":"Ada Obi", "phoneNumber":"+2348000000000"}
                """.formatted(email,password);
    }

    @Test
    void register_validRequest_returns200_withTokenAndUserId() throws Exception {
        UUID id = UUID.randomUUID();
        when(userService.signUp(any(RegisterDto.class))).thenReturn(new AuthResponse("jwt-token", id));

        mockMvc.perform(post("/api/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("ada@example.com","Str0ngP@ss1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").value("jwt-token"))
                .andExpect(jsonPath("$.userId").value(id.toString()));
    }

    @Test
    void register_invalidEmail_returns400_neverReachesTheService() throws Exception {
        mockMvc.perform(post("/api/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("not-an-email","Str0ngP@ss1"))
        ).andExpect(status().isBadRequest());

        verifyNoInteractions(userService);
    }


    @Test
    void register_emailTaken_returns409() throws Exception {
        when(userService.signUp(any(RegisterDto.class))).thenThrow(new EmailAlreadyExistException("ada@example.com"));

        mockMvc.perform(post("/api/users/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerJson("ada@example.com", "Str0ngP@ss1")))
                .andExpect(status().isConflict());

    }

    @Test
    void login_badCredentials_return401_withGenericMessage() throws Exception {
        when(userService.loginUser(any())).thenThrow(new BadCredentialsException("Invalid username or password"));

        mockMvc.perform(post("/api/users/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"ada@example.com\",\"password\":\"whatever1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid username or password"));
    }
}
