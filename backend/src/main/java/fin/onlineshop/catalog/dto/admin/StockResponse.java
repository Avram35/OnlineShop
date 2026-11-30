package fin.onlineshop.catalog.dto.admin;

import fin.onlineshop.catalog.entity.Stock;

public record StockResponse(Long productId, int quantity, int reserved, int available) {

    public static StockResponse of(Long productId, Stock stock)
    {
        return new StockResponse(productId, stock.getQuantity(), stock.getReserved(), stock.getAvailable());
    }
}
