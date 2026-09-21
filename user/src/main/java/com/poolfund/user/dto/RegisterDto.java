package com.poolfund.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterDto(
        @NotBlank(message = "Email is required")
        @Email(message = "Enter a email address")
        String email,

        @Size(max = 120, message = "Full name must be under 120 characters")
        String fullName,

        @Pattern(
                regexp = "^\\+?[0-9]{10,15}$",
                message = "Enter a valid phone number, including the country code (e.g. +2348000000000)"
        )
        String phoneNumber,

        @NotBlank(message = "Password is required")
        @Size(min = 8, message = "Password must be at least 8 characters long")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "password must contain at least one letter and one number")
        String password
) {
}
