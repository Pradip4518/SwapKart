package com.swapkart.dto.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 120)
    private String fullName;

    @Size(max = 25)
    private String phoneNumber;

    @Size(max = 500)
    private String bio;

    @Size(max = 180)
    private String locationName;

    @Size(max = 100)
    private String city;

    @Size(max = 100)
    private String state;

    private Double latitude;
    private Double longitude;
}
