package com.poolfund.user.service;

import com.poolfund.user.dto.AuthResponse;
import com.poolfund.user.dto.LoginDto;
import com.poolfund.user.dto.RegisterDto;
import com.poolfund.user.enums.Role;
import com.poolfund.user.exception.EmailAlreadyExistException;
import com.poolfund.user.model.User;
import com.poolfund.user.repository.UserRepository;
import com.poolfund.user.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import javax.swing.text.html.Option;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class UserServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    @InjectMocks
    private UserService userService;

    private static final RegisterDto REGISTER =
            new RegisterDto("ada@example.com","Ada Obi", "+2348000000000","Str0ngP@ss1" );

    @Test
    void register_duplicateEmail_throwsAndSavesNothing(){
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(true);

        assertThatThrownBy(()-> userService.signUp(REGISTER)).isInstanceOf(EmailAlreadyExistException.class);
        verify(userRepository, never()).saveAndFlush(any());
        verifyNoInteractions(passwordEncoder,jwtService);
    }

    @Test
    void register_storesHashNotRawPassword_andReturnsTokenAndId(){
        User persisted = TestUsers.withId();
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Str0ngP@ss1")).thenReturn("$2a$10$hashed");
        when(userRepository.saveAndFlush(any(User.class))).thenReturn(persisted);
        when(jwtService.generateToken(persisted)).thenReturn("jwt-token");

        AuthResponse response = userService.signUp(REGISTER);
        ArgumentCaptor<User> sent = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(sent.capture());
        assertThat(sent.getValue().getPasswordHash()).isEqualTo("$2a$10$hashed");
        assertThat(sent.getValue().getEmail()).isEqualTo("ada@example.com");
        assertThat(response.token()).isEqualTo("jwt-token");
        assertThat(response.userId()).isEqualTo(persisted.getId());
    }

    @Test
    void register_raceLostAtDatabase_mapsToEmailAlreadyExists_andIssuesNoToken(){
        when(userRepository.existsByEmail("ada@example.com")).thenReturn(false);
        when(passwordEncoder.encode("Str0ngP@ss1")).thenReturn("hash");
        when(userRepository.saveAndFlush(any(User.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate key value violates unique constraint"));
        assertThatThrownBy(()-> userService.signUp(REGISTER)).isInstanceOf(DataIntegrityViolationException.class);
        verifyNoInteractions(jwtService);
    }

    @Test
    void login_wrongPassword_throwsSameMessage_andIssuesNoToken(){
        User user = TestUsers.withId();
        when(userRepository.findByEmail("ada@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-pass1", user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(()->userService.loginUser( new LoginDto("ada@example.com", "wrong-pass1")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid username or password");

        verifyNoInteractions(jwtService);
    }

    @Test
    void login_success_returnsTokenAndUserId(){
        User user = TestUsers.withId();
        when(userRepository.findByEmail("ada@example.com")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("Str0ngP@ss1",user.getPasswordHash())).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("jwt-token");

        AuthResponse response = userService
                .loginUser(new LoginDto("ada@example.com","Str0ngP@ss1"));

        assertThat(response.userId()).isEqualTo(user.getId());
        assertThat(response.token()).isEqualTo("jwt-token");
    }


}
