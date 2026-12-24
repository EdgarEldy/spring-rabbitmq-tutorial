package com.edgareldy.springrabbitmqtutorial.inventoryservice.messaging.consumer;

import com.edgareldy.springrabbitmqtutorial.inventoryservice.config.RabbitMQConfig;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.entity.Stock;
import com.edgareldy.springrabbitmqtutorial.inventoryservice.repository.StockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Answers the optional request/reply (RPC) demo on {@code stock-check-rpc-queue}: reads the
 * live {@code stock_quantity} for the requested product id and returns it as the reply payload,
 * using Spring AMQP's direct reply-to support (the container replies to whatever {@code replyTo}
 * the requester set, here order-service's {@code StockCheckRpcClient} via
 * {@code RabbitTemplate.convertSendAndReceive}; no reply queue is declared by hand). Returns
 * {@code null} if the product has no stock row, which simply times out the caller rather than
 * answering with a misleading value. Runs on {@code rpcRabbitListenerContainerFactory}
 * (auto-acknowledge, no retry advice), not the manual-ack/retry factory {@code OrderEventConsumer}
 * uses: a quick, idempotent read has none of the at-least-once delivery concerns that queue's
 * topology exists for. The listener is given an explicit {@code id} for the same reason as
 * {@code OrderEventConsumer}: so a test can pause it through
 * {@code RabbitListenerEndpointRegistry} if it ever needs to simulate inventory-service being
 * unavailable from this side rather than order-service's own timeout.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
@Component
@RequiredArgsConstructor
public class StockCheckRpcConsumer {

    public static final String LISTENER_ID = "stockCheckRpcListener";

    private final StockRepository stockRepository;

    @RabbitListener(
            id = LISTENER_ID,
            queues = RabbitMQConfig.STOCK_CHECK_RPC_QUEUE,
            containerFactory = "rpcRabbitListenerContainerFactory")
    public Integer onStockCheckRequested(Long productId) {
        return stockRepository.findByProductId(productId)
                .map(Stock::getStockQuantity)
                .orElse(null);
    }
}
