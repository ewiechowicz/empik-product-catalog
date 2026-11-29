package com.empik.pim.api;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.empik.pim.api.Dtos.AttributeResponse;
import com.empik.pim.api.Dtos.DictionaryValueRequest;
import com.empik.pim.api.Dtos.DictionaryValueResponse;
import com.empik.pim.api.Dtos.PageResponse;
import com.empik.pim.domain.AttributeDefinition;
import com.empik.pim.domain.DictionaryValue;
import com.empik.pim.repository.AttributeDefinitionRepository;
import com.empik.pim.repository.DictionaryRepository;
import com.empik.pim.repository.DictionaryValueRepository;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/dictionaries")
public class DictionaryController {
    private final DictionaryRepository dictionaries;
    private final DictionaryValueRepository values;
    private final AttributeDefinitionRepository attributes;

    public DictionaryController(DictionaryRepository dictionaries, DictionaryValueRepository values,
                                AttributeDefinitionRepository attributes) {
        this.dictionaries = dictionaries;
        this.values = values;
        this.attributes = attributes;
    }

    @GetMapping("/attributes")
    @Transactional(readOnly = true)
    public List<AttributeResponse> attributes() {
        return attributes.findByTypeOrderByNameAscIdAsc(AttributeDefinition.Type.DICTIONARY)
                .stream()
                .map(attribute -> new AttributeResponse(attribute.getId(), attribute.getCode(),
                        attribute.getName(), attribute.getType().name(), attribute.isRequired(),
                        attribute.isMultiValued(), attribute.getDictionary().getId(),
                        attribute.getDictionary().getCode()))
                .toList();
    }

    @GetMapping("/values/{id}")
    @Transactional(readOnly = true)
    public DictionaryValueLookup lookup(@PathVariable Long id) {
        var value = values.findById(id).orElseThrow(
                () -> new BusinessException(HttpStatus.NOT_FOUND, "Dictionary value not found"));
        return new DictionaryValueLookup(value.getId(), value.getValue(), value.getDictionary().getId());
    }

    @GetMapping("/{dictionaryId}/values")
    public PageResponse<DictionaryValueResponse> search(@PathVariable Long dictionaryId,
                                                        @RequestParam(defaultValue = "") String search,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "20") int size) {
        if (!dictionaries.existsById(dictionaryId)) {
            throw new BusinessException(HttpStatus.NOT_FOUND, "Dictionary not found");
        }

        var result = values.findByDictionaryIdAndValueContainingIgnoreCase(dictionaryId, search.strip(),
                PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), Sort.by("value", "id")));
        return new PageResponse<>(result.getContent().stream().map(DictionaryController::response).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @PostMapping("/{dictionaryId}/values")
    @ResponseStatus(HttpStatus.CREATED)
    public DictionaryValueResponse create(@PathVariable Long dictionaryId,
                                          @Valid @RequestBody DictionaryValueRequest request) {
        var dictionary = dictionaries.findById(dictionaryId).orElseThrow(
                () -> new BusinessException(HttpStatus.NOT_FOUND, "Dictionary not found"));
        String value = request.value().strip();
        if (values.existsByDictionaryIdAndValueIgnoreCase(dictionaryId, value)) {
            throw duplicate();
        }

        var entity = new DictionaryValue();
        entity.setDictionary(dictionary);
        entity.setValue(value);
        try {
            return response(values.saveAndFlush(entity));
        } catch (DataIntegrityViolationException conflict) {
            if (values.existsByDictionaryIdAndValueIgnoreCase(dictionaryId, value)) {
                throw duplicate();
            }
            throw conflict;
        }
    }

    private static DictionaryValueResponse response(DictionaryValue value) {
        return new DictionaryValueResponse(value.getId(), value.getValue());
    }

    private static BusinessException duplicate() {
        return new BusinessException(HttpStatus.CONFLICT, "Dictionary value already exists");
    }

    public record DictionaryValueLookup(Long id, String value, Long dictionaryId) {}
}
