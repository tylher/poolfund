package com.poolfund.user.service;

import com.poolfund.user.dto.AuthResponse;
import com.poolfund.user.dto.LoginDto;
import com.poolfund.user.dto.RegisterDto;
import com.poolfund.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class UserService {
    private final UserRepository userRepository;


    public AuthResponse signUp(RegisterDto registerDto){
        if(userRepository.existByEmail(registerDto.email())){
            throw new
        }
    }

    public AuthResponse loginUser(LoginDto loginRequest){

    }
}
