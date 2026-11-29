package com.empik.pim.api;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.empik.pim.api.Dtos.DictionaryValueRequest;
import com.empik.pim.api.Dtos.DictionaryValueResponse;
import com.empik.pim.api.Dtos.PageResponse;
import com.empik.pim.domain.Dictionary;
import com.empik.pim.domain.DictionaryValue;
import com.empik.pim.repository.DictionaryRepository;
import com.empik.pim.repository.DictionaryValueRepository;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/dictionaries/{dictionaryId}/values")
public class DictionaryController {
    private final DictionaryRepository dictionaries;
    private final DictionaryValueRepository values;

    public DictionaryController(DictionaryRepository dictionaries, DictionaryValueRepository values){this.dictionaries=dictionaries;this.values=values;}

    @GetMapping
    public PageResponse<DictionaryValueResponse> search(@PathVariable Long dictionaryId,
                                                        @RequestParam(required=false) String search,
                                                        @RequestParam(defaultValue="0") int page,
                                                        @RequestParam(defaultValue="20") int size) {
        Dictionary dictionary=dictionaries.findById(dictionaryId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,"Dictionary not found"));
        org.springframework.data.domain.Page<DictionaryValue> result=values.search(dictionary.getId(),search,PageRequest.of(Math.max(page,0),Math.min(Math.max(size,1),100),Sort.by("value").ascending()));
        return new PageResponse<>(result.getContent().stream().map(v->new DictionaryValueResponse(v.getId(),v.getValue())).toList(),result.getNumber(),result.getSize(),result.getTotalElements(),result.getTotalPages());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DictionaryValueResponse create(@PathVariable Long dictionaryId,@Valid @RequestBody DictionaryValueRequest request) {
        Dictionary dictionary=dictionaries.findById(dictionaryId).orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND,"Dictionary not found"));
        String value=request.value().trim();
        if(values.existsByDictionaryIdAndValueIgnoreCase(dictionary.getId(),value)) throw new BusinessException(HttpStatus.CONFLICT,"Dictionary value already exists");
        DictionaryValue entity=new DictionaryValue(); entity.setDictionary(dictionary); entity.setValue(value);
        DictionaryValue saved=values.save(entity);
        return new DictionaryValueResponse(saved.getId(),saved.getValue());
    }
}
