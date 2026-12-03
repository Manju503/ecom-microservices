package com.ecommerce.order.controller;


import com.ecommerce.order.dto.OrderCreationResult;
import com.ecommerce.order.dto.OrderResponse;
import com.ecommerce.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    public ResponseEntity<?> createOrder(@RequestHeader("X-User-ID") String userId) {
//        return orderService.createOrder(userId)
//                .map(orderResponse -> new ResponseEntity<>(orderResponse, HttpStatus.CREATED))
//                .orElseGet(() -> ResponseEntity.badRequest().build());
        OrderCreationResult result = orderService.createOrder(userId);
        if(result.hasPriceChanged())
            return ResponseEntity.status(HttpStatus.CONFLICT).body(result.priceChange());

        if(result.orderResponse() == null)
            return ResponseEntity.badRequest().build();

        return ResponseEntity.status(HttpStatus.CREATED).body(result.orderResponse());

    }
}
