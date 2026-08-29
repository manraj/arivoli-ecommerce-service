package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.application.ProductService;
import com.arivoliacademy.ecommerce.dto.response.ProductResponse;
import com.arivoliacademy.maan.core.api.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/products")
@RequiredArgsConstructor
public class StorefrontProductController {

    private final ProductService productService;

    @GetMapping
    public ApiResponse<List<ProductResponse>> listProducts() {
        return ApiResponse.success(productService.listStorefrontProducts());
    }

    @GetMapping("/{productId}")
    public ApiResponse<ProductResponse> getProduct(@PathVariable String productId) {
        return ApiResponse.success(productService.getStorefrontProduct(productId));
    }
}
