package com.paylink.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateBillerRequest(

        @NotBlank(message = "Biller code is required")
        @Pattern(regexp = "[A-Z][A-Z0-9_]{1,29}", message = "Use capital letters, digits and underscore")
        String code,

        @NotBlank(message = "Biller name is required")
        @Size(max = 100, message = "Name cannot exceed 100 characters")
        String name
) {
}
