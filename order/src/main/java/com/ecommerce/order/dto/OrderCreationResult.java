package com.ecommerce.order.dto;

public record OrderCreationResult(
        OrderResponse orderResponse,
        PriceChangeResponse priceChange) {
    public boolean hasPriceChanged() {
        return priceChange != null;
    }
}
