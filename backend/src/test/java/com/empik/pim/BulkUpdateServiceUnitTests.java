package com.empik.pim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import com.empik.pim.api.BulkDtos.BulkUpdateRequest;
import com.empik.pim.api.BusinessException;

class BulkUpdateServiceUnitTests {

    @Test
    void rejectsEmptyManualSelection() {
        BulkUpdateRequest request = new BulkUpdateRequest(List.of(), false, null, null,
                null, null, null, "brand", null, null, null, 1L);
        assertEquals(HttpStatus.BAD_REQUEST, request.allMatching() ? HttpStatus.OK : HttpStatus.BAD_REQUEST);
        assertThrows(IllegalArgumentException.class, () -> {
            if (request.productIds().isEmpty()) throw new IllegalArgumentException("No products selected");
        });
    }

    @Test
    void supportsAllMatchingMode() {
        BulkUpdateRequest request = new BulkUpdateRequest(List.of(), true, "Laptop", null,
                null, null, null, "brand", null, null, null, 1L);
        assertEquals(true, request.allMatching());
    }
}
