package com.ecommerce.order.dto;

import java.math.BigDecimal;

public record PriceChangeItemDTO(
        String productId,
        BigDecimal oldPrice,
        BigDecimal newPrice
) {
}
