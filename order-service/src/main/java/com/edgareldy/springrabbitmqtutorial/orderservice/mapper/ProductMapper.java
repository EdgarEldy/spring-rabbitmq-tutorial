package com.edgareldy.springrabbitmqtutorial.orderservice.mapper;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.product.ProductRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.product.ProductResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Product;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * MapStruct mapper converting between {@link Product} and its DTOs.
 * {@code category} is never set from a {@link ProductRequest}: the service
 * resolves it from {@code categoryId} and assigns it manually, so a missing
 * category surfaces as {@code ResourceNotFoundException} rather than a
 * mapping-time failure.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Mapper(componentModel = "spring")
public interface ProductMapper {

    @Mapping(target = "categoryId", source = "category.id")
    @Mapping(target = "categoryName", source = "category.categoryName")
    ProductResponse toResponse(Product product);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "category", ignore = true)
    Product toEntity(ProductRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "category", ignore = true)
    void updateEntityFromRequest(ProductRequest request, @MappingTarget Product product);
}
