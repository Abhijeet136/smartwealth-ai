package com.smartwealth.ai.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartwealth.ai.model.Portfolio;
import com.smartwealth.ai.model.Portfolio.StockHolding;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

@Service
public class PortfolioService {

    private static final Logger logger = LoggerFactory.getLogger(PortfolioService.class);
    private static final String PORTFOLIO_FILE = "portfolio.json";
    
    private Portfolio portfolio;
    private final Map<String, Double> stockPrices = new HashMap<>();
    private final ObjectMapper objectMapper;

    public PortfolioService() {
        this.objectMapper = new ObjectMapper();
        
        // Initialize mock stock prices
        stockPrices.put("AAPL", 185.50);
        stockPrices.put("MSFT", 420.25);
        stockPrices.put("GOOGL", 175.80);
        stockPrices.put("AMZN", 180.10);
        stockPrices.put("TSLA", 220.40);

        // Load existing portfolio from file or initialize a fresh one
        loadPortfolio();
    }

    private void loadPortfolio() {
        File file = new File(PORTFOLIO_FILE);
        if (file.exists()) {
            try {
                logger.info("Loading existing portfolio from file: {}", file.getAbsolutePath());
                this.portfolio = objectMapper.readValue(file, Portfolio.class);
                logger.info("Successfully loaded portfolio.");
                return;
            } catch (IOException e) {
                logger.error("Failed to parse portfolio.json. Re-initializing default portfolio.", e);
            }
        }

        // Initialize mock starting portfolio (Starting cash: $5000)
        logger.info("No existing portfolio found. Initializing default mock portfolio.");
        ArrayList<StockHolding> holdings = new ArrayList<>();
        holdings.add(StockHolding.builder()
                .ticker("AAPL")
                .companyName("Apple Inc.")
                .shares(10)
                .averagePurchasePrice(170.00)
                .currentPrice(stockPrices.get("AAPL"))
                .build());
        holdings.add(StockHolding.builder()
                .ticker("MSFT")
                .companyName("Microsoft Corp.")
                .shares(5)
                .averagePurchasePrice(390.00)
                .currentPrice(stockPrices.get("MSFT"))
                .build());

        this.portfolio = Portfolio.builder()
                .cashBalance(5000.00)
                .holdings(holdings)
                .build();
        
        updateTotalPortfolioValue();
        savePortfolio();
    }

    private void savePortfolio() {
        try {
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(new File(PORTFOLIO_FILE), this.portfolio);
            logger.info("Saved updated portfolio state to file: {}", PORTFOLIO_FILE);
        } catch (IOException e) {
            logger.error("Failed to save portfolio state to disk", e);
        }
    }

    public Portfolio getPortfolio() {
        // Refresh current prices in holdings
        for (StockHolding holding : portfolio.getHoldings()) {
            holding.setCurrentPrice(getCurrentStockPrice(holding.getTicker()));
        }
        updateTotalPortfolioValue();
        return portfolio;
    }

    public double getCurrentStockPrice(String ticker) {
        return stockPrices.getOrDefault(ticker.toUpperCase(), 0.0);
    }

    public String executeTransaction(String ticker, String type, double shares) {
        // Validation Checks
        if (shares <= 0) {
            return "Error: Transaction shares must be a positive number greater than 0.";
        }
        
        ticker = ticker.toUpperCase();
        double price = getCurrentStockPrice(ticker);
        if (price == 0.0) {
            return "Error: Unsupported or invalid ticker symbol: " + ticker + ". Supported tickers are: AAPL, MSFT, GOOGL, AMZN, TSLA.";
        }

        double totalCost = price * shares;
        if ("BUY".equalsIgnoreCase(type)) {
            if (portfolio.getCashBalance() < totalCost) {
                return String.format("Error: Insufficient cash. Transaction cost is $%.2f, but cash balance is $%.2f",
                        totalCost, portfolio.getCashBalance());
            }

            portfolio.setCashBalance(portfolio.getCashBalance() - totalCost);

            // Find existing holding
            StockHolding existingHolding = null;
            for (StockHolding holding : portfolio.getHoldings()) {
                if (holding.getTicker().equals(ticker)) {
                    existingHolding = holding;
                    break;
                }
            }

            if (existingHolding != null) {
                double newShares = existingHolding.getShares() + shares;
                double newAvgPrice = ((existingHolding.getAveragePurchasePrice() * existingHolding.getShares()) + totalCost) / newShares;
                existingHolding.setShares(newShares);
                existingHolding.setAveragePurchasePrice(newAvgPrice);
            } else {
                portfolio.getHoldings().add(StockHolding.builder()
                        .ticker(ticker)
                        .companyName(ticker + " Corp.")
                        .shares(shares)
                        .averagePurchasePrice(price)
                        .currentPrice(price)
                        .build());
            }
            updateTotalPortfolioValue();
            savePortfolio(); // Persist changes
            return String.format("Successfully bought %.2f shares of %s at $%.2f per share. Total cost: $%.2f",
                    shares, ticker, price, totalCost);

        } else if ("SELL".equalsIgnoreCase(type)) {
            StockHolding existingHolding = null;
            for (StockHolding holding : portfolio.getHoldings()) {
                if (holding.getTicker().equals(ticker)) {
                    existingHolding = holding;
                    break;
                }
            }

            if (existingHolding == null || existingHolding.getShares() < shares) {
                return String.format("Error: Insufficient shares. You own %s shares of %s.",
                        existingHolding != null ? String.valueOf(existingHolding.getShares()) : "0", ticker);
            }

            portfolio.setCashBalance(portfolio.getCashBalance() + totalCost);
            existingHolding.setShares(existingHolding.getShares() - shares);

            // Remove holding if all shares sold
            if (existingHolding.getShares() == 0) {
                portfolio.getHoldings().remove(existingHolding);
            }

            updateTotalPortfolioValue();
            savePortfolio(); // Persist changes
            return String.format("Successfully sold %.2f shares of %s at $%.2f per share. Total credit: $%.2f",
                    shares, ticker, price, totalCost);
        }

        return "Error: Invalid transaction type. Use BUY or SELL.";
    }

    private void updateTotalPortfolioValue() {
        double holdingsValue = portfolio.getHoldings().stream()
                .mapToDouble(h -> h.getShares() * h.getCurrentPrice())
                .sum();
        portfolio.setTotalPortfolioValue(portfolio.getCashBalance() + holdingsValue);
    }
}
