package com.ecommerce.order.dto;

import java.util.List;

public record PriceChangeResponse(
        String message,
        boolean priceChanged,
        List<PriceChangeItemDTO> changedItem
) {

}
