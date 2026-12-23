package com.edgareldy.springrabbitmqtutorial.orderservice.mapper;

import com.edgareldy.springrabbitmqtutorial.orderservice.dto.category.CategoryRequest;
import com.edgareldy.springrabbitmqtutorial.orderservice.dto.category.CategoryResponse;
import com.edgareldy.springrabbitmqtutorial.orderservice.entity.Category;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

/**
 * MapStruct mapper converting between {@link Category} and its DTOs.
 * {@code id} and {@code products} are never set from a {@link CategoryRequest}:
 * {@code id} is database-generated, {@code products} is the reverse side of
 * the relation, populated by {@code Product}, not by a category write.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Mapper(componentModel = "spring")
public interface CategoryMapper {

    CategoryResponse toResponse(Category category);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "products", ignore = true)
    Category toEntity(CategoryRequest request);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "products", ignore = true)
    void updateEntityFromRequest(CategoryRequest request, @MappingTarget Category category);
}
