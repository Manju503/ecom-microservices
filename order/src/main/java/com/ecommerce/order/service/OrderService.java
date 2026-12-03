
package com.ecommerce.order.service;

import com.ecommerce.order.dto.*;
import com.ecommerce.order.exception.*;
import com.ecommerce.order.model.*;
import com.ecommerce.order.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartService cartService;
    private final RestClient restClient;

    public OrderCreationResult createOrder(String userId) {

        // 1. Validate cart
        List<CartItem> cartItems = cartService.getCartItems(userId);

        if (cartItems.isEmpty()) {
            return new OrderCreationResult(null, null);
        }

        // 2. Validate user
        fetchUser(userId);

        // 3. Validate current product details
        List<PriceChangeItemDTO> changedItems = new ArrayList<>();

        for (CartItem item : cartItems) {

            if (item.getQuantity() == null || item.getQuantity() <= 0
                    || item.getPrice() == null) {
                //In Java, IllegalStateException is an unchecked runtime exception thrown when a method is called at an illegal or inappropriate time.
                //According to the Oracle Java Documentation, it signals that the Java environment or application is not in the right state to perform the requested operation
                throw new InvalidCartException("Invalid cart item: " + item.getProductId());
            }

            ProductResponseDTO product = fetchProduct(item.getProductId());

            // Validate product availability
            if (!Boolean.TRUE.equals(product.getActive())) {
                throw new ProductNotAvailableException(
                        "Product is inactive: " + item.getProductId()
                );
            }

            if (product.getStockQuantity() == null
                    || product.getPrice() == null) {
                throw new ProductServiceException(
                        "Product Service returned incomplete product details"
                );
            }

            // Validate stock
            if (product.getStockQuantity() < item.getQuantity()) {
                throw new InsufficientStockException(
                        "Insufficient stock for product: " + item.getProductId()
                );
            }

            // Compare prices
            if (item.getPrice().compareTo(product.getPrice()) != 0) {
                changedItems.add(
                        new PriceChangeItemDTO(
                                item.getProductId(),
                                item.getPrice(),
                                product.getPrice()
                        )
                );
            }
        }

        // 4. Stop checkout if prices changed
        if (!changedItems.isEmpty()) {

            PriceChangeResponse priceChangeResponse =
                    new PriceChangeResponse(
                            "Product prices have changed. Please review your cart.",
                            true,
                            changedItems
                    );

            return new OrderCreationResult(null, priceChangeResponse);
        }

        // 5. Calculate order total
        BigDecimal totalPrice = cartItems.stream()
                .map(item -> item.getPrice().multiply(
                        BigDecimal.valueOf(item.getQuantity())
                ))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 6. Create order
        Order order = new Order();
        order.setUserId(userId);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setTotalAmount(totalPrice);

        List<OrderItem> orderItems = cartItems.stream()
                .map(item -> new OrderItem(
                        null,
                        item.getProductId(),
                        item.getQuantity(),
                        item.getPrice(),
                        order
                ))
                .toList();

        order.setItems(orderItems);

        Order savedOrder = orderRepository.save(order);

        // 7. Clear cart after successful order creation
        cartService.clearCart(userId);

        return new OrderCreationResult(
                mapToOrderResponse(savedOrder),
                null
        );
    }

    // Fetch user from User Service
    private UserResponseDTO fetchUser(String userId) {

        try {
            UserResponseDTO user = restClient.get()
                    .uri("http://localhost:8082/api/users/{id}", userId)
                    .retrieve()
                    .onStatus(status -> status.value() == 404,
                            (request, response) -> {
                                throw new UserNotFoundException(
                                        "User not found: " + userId
                                );
                            })
                    .onStatus(HttpStatusCode::isError,
                            (request, response) -> {
                                throw new UserServiceException(
                                        "User Service returned HTTP "
                                                + response.getStatusCode()
                                );
                            })
                    .body(UserResponseDTO.class);

            if (user == null) {
                throw new UserServiceException(
                        "User Service returned an empty response"
                );
            }

            return user;

        } catch (ResourceAccessException ex) {
            throw new UserServiceException(
                    "User Service is currently unavailable", ex
            );
        }
    }

    // Fetch product from Product Service
    private ProductResponseDTO fetchProduct(String productId) {

        try {
            ProductResponseDTO product = restClient.get()
                    .uri("http://localhost:8081/api/products/{id}", productId)
                    .retrieve()
                    .onStatus(status -> status.value() == 404,
                            (request, response) -> {
                                throw new ProductNotAvailableException(
                                        "Product not found: " + productId
                                );
                            })
                    .onStatus(HttpStatusCode::isError,
                            (request, response) -> {
                                throw new ProductServiceException(
                                        "Product Service returned HTTP "
                                                + response.getStatusCode()
                                );
                            })
                    .body(ProductResponseDTO.class);

            if (product == null) {
                throw new ProductServiceException(
                        "Product Service returned an empty response"
                );
            }

            return product;

        } catch (ResourceAccessException ex) {
            throw new ProductServiceException(
                    "Product Service is currently unavailable", ex
            );
        }
    }

    private OrderResponse mapToOrderResponse(Order order) {

        return new OrderResponse(
                order.getId(),
                order.getTotalAmount(),
                order.getStatus(),
                order.getItems().stream()
                        .map(orderItem -> new OrderItemDTO(
                                orderItem.getId(),
                                orderItem.getProductId(),
                                orderItem.getQuantity(),
                                orderItem.getPrice(),
                                orderItem.getPrice().multiply(
                                        BigDecimal.valueOf(
                                                orderItem.getQuantity()
                                        )
                                )
                        ))
                        .toList(),
                order.getCreatedAt()
        );
    }
}
