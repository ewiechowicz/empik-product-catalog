package com.empik.pim;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import com.empik.pim.api.BusinessException;
import com.empik.pim.api.DictionaryController;
import com.empik.pim.api.Dtos.DictionaryValueRequest;
import com.empik.pim.domain.Dictionary;
import com.empik.pim.repository.AttributeDefinitionRepository;
import com.empik.pim.repository.DictionaryRepository;
import com.empik.pim.repository.DictionaryValueRepository;

class DictionaryControllerUnitTests {
    private final DictionaryRepository dictionaries = mock(DictionaryRepository.class);
    private final DictionaryValueRepository values = mock(DictionaryValueRepository.class);
    private final DictionaryController controller = new DictionaryController(
            dictionaries, values, mock(AttributeDefinitionRepository.class));

    @Test
    void mapsConcurrentDuplicateToConflictAfterTheInsertFails() {
        when(dictionaries.findById(1L)).thenReturn(Optional.of(new Dictionary()));
        when(values.existsByDictionaryIdAndValueIgnoreCase(1L, "Sample")).thenReturn(false, true);
        when(values.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("Duplicate key"));

        var error = assertThrows(BusinessException.class,
                () -> controller.create(1L, new DictionaryValueRequest(" Sample ")));
        assertEquals(HttpStatus.CONFLICT, error.status());
        assertEquals("Dictionary value already exists", error.getMessage());
    }

    @Test
    void preservesAnUnrelatedConstraintFailure() {
        var failure = new DataIntegrityViolationException("Foreign key violation");
        when(dictionaries.findById(1L)).thenReturn(Optional.of(new Dictionary()));
        when(values.saveAndFlush(any())).thenThrow(failure);

        assertSame(failure, assertThrows(DataIntegrityViolationException.class,
                () -> controller.create(1L, new DictionaryValueRequest("Sample"))));
    }
}
