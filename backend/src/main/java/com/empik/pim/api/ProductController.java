package com.empik.pim.api;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.empik.pim.api.Dtos.PageResponse;
import com.empik.pim.api.Dtos.ProductRequest;
import com.empik.pim.api.Dtos.ProductResponse;
import com.empik.pim.service.ProductService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService products;

    public ProductController(ProductService products){this.products=products;}

    @GetMapping
    public PageResponse<ProductResponse> list(@RequestParam(required=false) String name,
                                              @RequestParam(required=false) String ean,
                                              @RequestParam(required=false) Long categoryId,
                                              @RequestParam(required=false) String status,
                                              @RequestParam(required=false) Long dictionaryValueId,
                                              @RequestParam(defaultValue="0") int page,
                                              @RequestParam(defaultValue="20") int size,
                                              @RequestParam(defaultValue="name") String sort,
                                              @RequestParam(defaultValue="asc") String direction) {
        return products.list(name,ean,categoryId,status,dictionaryValueId,page,size,sort,direction);
    }

    @GetMapping("/{id}")
    public ProductResponse get(@PathVariable Long id){return products.get(id);}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest request){return products.create(request);}

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Long id,@Valid @RequestBody ProductRequest request){return products.update(id,request);}
}
