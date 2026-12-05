package com.simplysip.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class RatingSummaryResponse {

    private final Double averageRating;
    private final long reviewCount;
}