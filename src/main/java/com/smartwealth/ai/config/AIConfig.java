package com.smartwealth.ai.config;

import com.smartwealth.ai.model.Portfolio;
import com.smartwealth.ai.service.PortfolioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Description;

import java.io.File;
import java.util.function.Function;

@Configuration
public class AIConfig {

    private static final Logger logger = LoggerFactory.getLogger(AIConfig.class);
    public static final String VECTOR_STORE_FILE = "vector_store.json";

    @org.springframework.beans.factory.annotation.Value("${spring.ai.google.genai.api-key}")
    private String apiKey;

    @Bean
    public org.springframework.ai.google.genai.GoogleGenAiEmbeddingConnectionDetails googleGenAiEmbeddingConnectionDetails() {
        return org.springframework.ai.google.genai.GoogleGenAiEmbeddingConnectionDetails.builder()
                .apiKey(apiKey)
                .build();
    }

    @Bean
    public VectorStore vectorStore(EmbeddingModel embeddingModel) {
        SimpleVectorStore vectorStore = SimpleVectorStore.builder(embeddingModel).build();
        
        File file = new File(VECTOR_STORE_FILE);
        if (file.exists()) {
            try {
                logger.info("Loading existing vector store from file: {}", file.getAbsolutePath());
                vectorStore.load(file);
                logger.info("Successfully loaded vector store.");
            } catch (Exception e) {
                logger.error("Failed to load vector store from file. Starting fresh.", e);
            }
        } else {
            logger.info("No existing vector store file found. Initializing empty vector store.");
        }
        
        return vectorStore;
    }

    // --- TOOL CALLING / FUNCTION DEFINITIONS ---

    // 1. Get User Portfolio Tool
    public record PortfolioRequest() {}

    @Bean
    @Description("Retrieve the user's current wealth portfolio, including cash balance and stock holdings.")
    public Function<PortfolioRequest, Portfolio> getUserPortfolio(PortfolioService portfolioService) {
        return request -> {
            logger.info("Tool called: getUserPortfolio");
            return portfolioService.getPortfolio();
        };
    }

    // 2. Get Stock Price Tool
    public record StockPriceRequest(String ticker) {}
    public record StockPriceResponse(String ticker, double price) {}

    @Bean
    @Description("Retrieve the current live stock price for a given stock ticker symbol (e.g. AAPL, MSFT, TSLA, GOOGL, AMZN).")
    public Function<StockPriceRequest, StockPriceResponse> getStockPrice(PortfolioService portfolioService) {
        return request -> {
            logger.info("Tool called: getStockPrice for ticker: {}", request.ticker());
            double price = portfolioService.getCurrentStockPrice(request.ticker());
            return new StockPriceResponse(request.ticker(), price);
        };
    }

    // 3. Execute Stock Transaction Tool (BUY/SELL)
    public record TransactionRequest(String ticker, String action, double shares) {}
    public record TransactionResponse(String statusMessage, boolean success) {}

    @Bean
    @Description("Execute a transaction to buy or sell a specific stock for the user. Action must be 'BUY' or 'SELL'. Ticker must be the stock symbol.")
    public Function<TransactionRequest, TransactionResponse> executeTransaction(PortfolioService portfolioService) {
        return request -> {
            logger.info("Tool called: executeTransaction (action={}, ticker={}, shares={})",
                    request.action(), request.ticker(), request.shares());
            String result = portfolioService.executeTransaction(request.ticker(), request.action(), request.shares());
            boolean success = !result.startsWith("Error");
            return new TransactionResponse(result, success);
        };
    }

    // 4. Calculate Compound Interest Tool
    public record InterestRequest(double principal, double annualRatePercent, int years) {}
    public record InterestResponse(double finalValue, double totalInterestEarned, String projectionDetails) {}

    @Bean
    @Description("Calculate compound interest projections given a principal amount, annual interest rate percentage, and duration in years.")
    public Function<InterestRequest, InterestResponse> calculateCompoundInterest() {
        return request -> {
            logger.info("Tool called: calculateCompoundInterest (principal={}, rate={}%, years={})",
                    request.principal(), request.annualRatePercent(), request.years());
            
            double rateFraction = request.annualRatePercent() / 100.0;
            // Compound monthly (n = 12)
            int n = 12;
            double finalValue = request.principal() * Math.pow(1 + (rateFraction / n), n * request.years());
            double interestEarned = finalValue - request.principal();

            String details = String.format("A principal of $%.2f at an annual rate of %.2f%% compounded monthly for %d years will grow to $%.2f.",
                    request.principal(), request.annualRatePercent(), request.years(), finalValue);
            
            return new InterestResponse(finalValue, interestEarned, details);
        };
    }
}
