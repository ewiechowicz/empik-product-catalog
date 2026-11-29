package com.empik.pim.api;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.empik.pim.api.BulkDtos.BulkUpdateRequest;
import com.empik.pim.api.BulkDtos.BulkUpdateResult;
import com.empik.pim.service.BulkUpdateService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/products/bulk")
public class BulkUpdateController {
    private final BulkUpdateService service;

    public BulkUpdateController(BulkUpdateService service) {
        this.service = service;
    }

    @PostMapping("/attribute")
    public BulkUpdateResult update(@Valid @RequestBody BulkUpdateRequest request) {
        return service.update(request);
    }
}
