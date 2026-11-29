package com.empik.pim.admin;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/data")
public class DataGeneratorController {
    private final DataGeneratorService generator;

    public DataGeneratorController(DataGeneratorService generator) {
        this.generator = generator;
    }

    @PostMapping("/generate")
    public DataGeneratorService.GenerationResult generate(
            @RequestParam(defaultValue="small") String profile,
            @RequestParam(defaultValue="100") int products,
            @RequestParam(defaultValue="20") int categories,
            @RequestParam(defaultValue="30") int attributes,
            @RequestParam(defaultValue="100") int dictionaryValues,
            @RequestParam(defaultValue="20") int valuesPerProduct,
            @RequestParam(defaultValue="20261129") long seed,
            @RequestParam(defaultValue="") String confirm) {
        if (!"RESET".equals(confirm)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Destructive generation requires confirm=RESET");
        }
        if (!profile.equalsIgnoreCase("small") && !profile.equalsIgnoreCase("full")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "profile must be small or full");
        }
        return generator.generate(profile, products, categories, attributes,
                dictionaryValues, valuesPerProduct, seed);
    }
}
