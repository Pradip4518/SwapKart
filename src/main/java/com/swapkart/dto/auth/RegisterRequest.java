package com.swapkart.dto.auth;

import com.swapkart.validation.StrongPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RegisterRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
    private String fullName;

    @NotBlank(message = "Email is required")
    @Email(message = "Please enter a valid email address")
    @Size(max = 180)
    private String email;

    @NotBlank(message = "Password is required")
    @StrongPassword
    private String password;

    @Size(max = 25, message = "Phone number is too long")
    private String phoneNumber;

    @Size(max = 180)
    private String locationName;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String state;

    private Double latitude;
    private Double longitude;
}
