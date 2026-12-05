package com.simplysip.service;

import com.simplysip.dto.RatingSummaryResponse;
import com.simplysip.repository.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class RatingSummaryBatchService {

    private final ReviewRepository reviews;

    public RatingSummaryBatchService(ReviewRepository reviews) {
        this.reviews = reviews;
    }

    public Map<Long, RatingSummaryResponse> drinkSummaries() {
        return reviews.findAllDrinkRatingSummaries().stream()
                .collect(Collectors.toMap(
                        ReviewRepository.RatingRow::getTargetId,
                        row -> new RatingSummaryResponse(
                                row.getAverageRating(),
                                row.getReviewCount())
                ));
    }

    public Map<Long, RatingSummaryResponse> cafeSummaries() {
        return reviews.findAllCafeRatingSummaries().stream()
                .collect(Collectors.toMap(
                        ReviewRepository.RatingRow::getTargetId,
                        row -> new RatingSummaryResponse(
                                row.getAverageRating(),
                                row.getReviewCount())
                ));
    }
}