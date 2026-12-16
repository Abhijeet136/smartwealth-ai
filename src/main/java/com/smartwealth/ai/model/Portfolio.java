package com.smartwealth.ai.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Portfolio {
    private double cashBalance;
    private List<StockHolding> holdings;
    private double totalPortfolioValue;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StockHolding {
        private String ticker;
        private String companyName;
        private double shares;
        private double averagePurchasePrice;
        private double currentPrice;

    }
}
