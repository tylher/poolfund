package com.poolfund.user.controller;

import com.poolfund.user.dto.AuthResponse;
import com.poolfund.user.dto.LoginDto;
import com.poolfund.user.dto.RegisterDto;
import com.poolfund.user.dto.UserResponse;
import com.poolfund.user.service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.parameters.P;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Controller
@RequiredArgsConstructor
@RequestMapping("api/users")
public class UserController {

    private final UserService userService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> loginUser(@Valid @RequestBody LoginDto loginDto) {
        AuthResponse response = userService.loginUser(loginDto);

        return new ResponseEntity<>(response, HttpStatus.OK);
    }

    @PostMapping("/signup")
    public ResponseEntity<AuthResponse> registerUser(@Valid @RequestBody RegisterDto registerDto) {
        AuthResponse res = userService.signUp(registerDto);

        return new ResponseEntity<>(res, HttpStatus.CREATED);
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserResponse> getUser(@PathVariable UUID userId){
        UserResponse res = userService.getUser(userId);
        return new ResponseEntity<>(res, HttpStatus.OK);
    }
}