package com.empik.pim.api;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class Dtos {
    private Dtos() {}

    public record AttributeValueRequest(@NotBlank String attributeCode, String textValue,
                                        BigDecimal numberValue, Boolean booleanValue,
                                        Long dictionaryValueId) {}

    public record ProductRequest(@NotBlank String ean, @NotBlank String name,
                                 @NotNull Long categoryId, @NotNull String status,
                                 Long version, List<AttributeValueRequest> attributeValues) {}

    public record AttributeResponse(Long id, String code, String name, String type,
                                    boolean required, boolean multiValued,
                                    Long dictionaryId, String dictionaryCode) {}

    public record CategoryResponse(Long id, Long parentId, String name,
                                   List<CategoryResponse> children,
                                   List<AttributeResponse> attributes) {}

    public record CompletenessResponse(int populatedRequired, int totalRequired) {}

    public record ProductResponse(Long id, String ean, String name, Long categoryId,
                                  String categoryPath, String status, long version,
                                  Instant updatedAt, CompletenessResponse completeness,
                                  List<AttributeValueResponse> attributeValues) {}

    public record AttributeValueResponse(String attributeCode, String textValue,
                                         BigDecimal numberValue, Boolean booleanValue,
                                         Long dictionaryValueId, String dictionaryValue) {}

    public record PageResponse<T>(List<T> content, int page, int size, long totalElements,
                                  int totalPages) {}

    public record DictionaryValueRequest(@NotBlank @Size(max = 255) String value) {}

    public record DictionaryValueResponse(Long id, String value) {}
}
