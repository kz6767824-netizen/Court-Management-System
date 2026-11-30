package com.ejudiciary.causelist.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.ejudiciary.hearing.dto.HearingResponse;

/** UC-08: a cause list with its entries in hearing-time order. */
public record CauseListResponse(
        Long id,
        String listNumber,
        LocalDate hearingDate,
        LocalDateTime generatedAt,
        boolean published,
        List<Entry> entries) {

    public record Entry(int sequenceNumber, HearingResponse hearing) {
    }
}
