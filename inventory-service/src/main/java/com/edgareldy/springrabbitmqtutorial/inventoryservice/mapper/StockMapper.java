package com.edgareldy.springrabbitmqtutorial.inventoryservice.mapper;

import com.edgareldy.springrabbitmqtutorial.inventoryservice.dto.stock.StockResponse;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.entity.Stock;
import org.mapstruct.Mapper;

/**
 * MapStruct mapper converting a {@link Stock} entity to its read-only DTO.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
@Mapper(componentModel = "spring")
public interface StockMapper {

    StockResponse toResponse(Stock stock);
}
