package com.poolfund.user.service;

import com.poolfund.user.dto.AuthResponse;
import com.poolfund.user.dto.LoginDto;
import com.poolfund.user.dto.RegisterDto;
import com.poolfund.user.dto.UserResponse;
import com.poolfund.user.enums.Role;
import com.poolfund.user.exception.EmailAlreadyExistException;
import com.poolfund.user.exception.NotfoundException;
import com.poolfund.user.model.User;
import com.poolfund.user.repository.UserRepository;
import com.poolfund.user.service.JwtService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;


    public AuthResponse signUp(RegisterDto registerDto){
        if(userRepository.existsByEmail(registerDto.email())){
            throw new EmailAlreadyExistException(registerDto.email());
        }
        User newUser = new User();
        newUser.setEmail(registerDto.email());
        newUser.setFullName(registerDto.fullName());
        newUser.setPasswordHash(passwordEncoder.encode(registerDto.password()));
        newUser.setPhoneNumber(registerDto.phoneNumber());
        newUser.setRole(Role.MEMBER);

        User saved = userRepository.saveAndFlush(newUser);

        String token = jwtService.generateToken(saved);
        return new AuthResponse(token,saved.getId());
    }

    public AuthResponse loginUser(LoginDto loginRequest){
        User savedUser = userRepository.findByEmail(loginRequest.email()).orElseThrow(
                ()-> new BadCredentialsException("Invalid username or password")
        );

        boolean passwordMatches = passwordEncoder.matches(loginRequest.password(),savedUser.getPasswordHash());
        if(!passwordMatches){
            throw new BadCredentialsException("Invalid username or password");
        }
        String token  = jwtService.generateToken(savedUser);
        return new AuthResponse(token,savedUser.getId());
    }

    public UserResponse getUser( UUID id){
        return userRepository.findById(id).map(
                (user)-> new UserResponse(user.getId(), user.getEmail(), user.getFullName())
        ).orElseThrow(
                ()-> new NotfoundException("User not found: " + id )
        );
    }
}
