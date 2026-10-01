package com.poolfund.user.service;

import com.poolfund.user.dto.AuthResponse;
import com.poolfund.user.dto.LoginDto;
import com.poolfund.user.dto.RegisterDto;
import com.poolfund.user.enums.Role;
import com.poolfund.user.exception.EmailAlreadyExistException;
import com.poolfund.user.exception.NotfoundException;
import com.poolfund.user.model.User;
import com.poolfund.user.repository.UserRepository;
import com.poolfund.user.service.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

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

        userRepository.save(newUser);

        String token = jwtService.generateToken(newUser);
        return new AuthResponse(token,newUser.getId());
    }

    public AuthResponse loginUser(LoginDto loginRequest){
        User savedUser = userRepository.findByEmail(loginRequest.email()).orElseThrow(
                ()-> new NotfoundException("User does not exist")
        );

        boolean passwordMatches = passwordEncoder.matches(loginRequest.password(),savedUser.getPasswordHash());
        if(!passwordMatches){
            throw new BadCredentialsException("Invalid username or password");
        }
        String token  = jwtService.generateToken(savedUser);
        return new AuthResponse(token,savedUser.getId());
    }
}
