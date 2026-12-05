package com.simplysip.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class UpdateReviewRequest {

    @NotNull(message = "Rating is required")
    @DecimalMin(value = "1", message = "Rating must be at least 1")
    @DecimalMax(value = "5", message = "Rating cannot exceed 5")
    @Digits(integer = 1, fraction = 0,
            message = "Rating must be a whole number")
    private BigDecimal rating;

    @Size(max = 2000, message = "Feedback cannot exceed 2000 characters")
    private String feedback;
}
