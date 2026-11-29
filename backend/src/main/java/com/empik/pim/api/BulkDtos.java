package com.empik.pim.api;

import java.math.BigDecimal;
import java.util.List;

import jakarta.validation.constraints.NotBlank;

public final class BulkDtos {
    private BulkDtos() {}

    public record BulkUpdateRequest(List<Long> productIds, boolean allMatching,
                                    String name, String ean, Long categoryId, String status,
                                    Long dictionaryValueId, @NotBlank String attributeCode,
                                    String textValue, BigDecimal numberValue,
                                    Boolean booleanValue, Long dictionaryValueIdToSet) {}

    public record BulkUpdateResult(int successful, int skipped, int failed,
                                   List<Long> failedProductIds) {}
}
