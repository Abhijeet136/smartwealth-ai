package com.smartwealth.ai.controller;

import com.smartwealth.ai.model.ChatRequest;
import com.smartwealth.ai.model.ChatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/chat")
@CrossOrigin(origins = "*")
public class ChatController {

    private static final Logger logger = LoggerFactory.getLogger(ChatController.class);

    private final ChatModel chatModel;
    private final VectorStore vectorStore;
    private final ChatMemoryRepository chatMemoryRepository;

    @Value("${spring.ai.google.genai.chat.options.model:gemini-3.5-flash-lite}")
    private String chatModelName;

    public ChatController(ChatModel chatModel, VectorStore vectorStore, ChatMemoryRepository chatMemoryRepository) {
        this.chatModel = chatModel;
        this.vectorStore = vectorStore;
        this.chatMemoryRepository = chatMemoryRepository;
    }

    @PostMapping
    public ResponseEntity<ChatResponse> chat(@RequestBody ChatRequest request) {
        String userMessageText = request.message();
        String sessionId = request.sessionId();
        logger.info("Received user chat request for session [{}]: {}", sessionId, userMessageText);

        try {
            // 1. RAG: Search the Vector Store for relevant context from uploaded files
            List<Document> similarDocuments = vectorStore.similaritySearch(
                    SearchRequest.builder().query(userMessageText).topK(3).build()
            );
            
            String documentContext = "";
            if (!similarDocuments.isEmpty()) {
                documentContext = similarDocuments.stream()
                        .map(Document::getText)
                        .collect(Collectors.joining("\n\n"));
                logger.info("RAG search returned {} relevant document chunks.", similarDocuments.size());
            } else {
                logger.info("RAG search returned no relevant context.");
            }

            // 2. Build the System Persona and Inject RAG Context
            String systemInstructions = String.format("""
                    You are a premium, professional AI Wealth and Investment Advisor named SmartWealth-AI.
                    Your goal is to provide insightful, accurate financial advice, analyze investment opportunities, and execute transactions on behalf of the user.
                    
                    Use the following retrieved context from uploaded documents to answer questions if it is relevant:
                    ---------------------
                    %s
                    ---------------------
                    
                    You have access to real-time tools to check the user's active portfolio (cash and stocks), retrieve stock prices, execute transactions (BUY/SELL), and run compound interest calculations.
                    When answering, dynamically use these tools as needed. If you execute a transaction, summarize the result clearly.
                    If the context doesn't contain the answer, use your pre-trained knowledge or tools to assist.
                    Always format numbers as currency (e.g. $1,234.56).
                    """, documentContext);

            SystemMessage systemMessage = new SystemMessage(systemInstructions);
            UserMessage userMessage = new UserMessage(userMessageText);

            // 3. Load Chat History for stateful conversation using ChatMemoryRepository
            List<Message> history = chatMemoryRepository.findByConversationId(sessionId);
            logger.info("Loaded {} historical messages from ChatMemoryRepository for session [{}].", history.size(), sessionId);

            // 4. Assemble all messages (System prompt + History + Current User message)
            List<Message> promptMessages = new ArrayList<>();
            promptMessages.add(systemMessage); // Always at the top
            promptMessages.addAll(history);    // Historical context
            promptMessages.add(userMessage);   // Current message

            // 5. Configure Chat Options with registered Tools
            GoogleGenAiChatOptions options = GoogleGenAiChatOptions.builder()
                    .model(chatModelName)
                    .toolNames(Set.of("getUserPortfolio", "getStockPrice", "executeTransaction", "calculateCompoundInterest"))
                    .build();

            // 6. Invoke LLM
            Prompt prompt = new Prompt(promptMessages, options);
            logger.info("Calling Gemini LLM model for session [{}]...", sessionId);
            org.springframework.ai.chat.model.ChatResponse modelResponse = chatModel.call(prompt);

            Message aiMessage = modelResponse.getResult().getOutput();
            String aiResponseText = aiMessage.getText();
            logger.info("Gemini LLM response generated successfully.");

            // 7. Save current turn (user message & bot reply) to ChatMemoryRepository
            List<Message> updatedHistory = new ArrayList<>(history);
            updatedHistory.add(userMessage);
            updatedHistory.add(aiMessage);
            chatMemoryRepository.saveAll(sessionId, updatedHistory);
            logger.debug("Saved chat turn to ChatMemoryRepository for session [{}].", sessionId);

            return ResponseEntity.ok(new ChatResponse(aiResponseText));

        } catch (Exception e) {
            logger.error("Error during chat processing for session [{}]", sessionId, e);
            return ResponseEntity.status(500)
                    .body(new ChatResponse("Sorry, I encountered an error while processing your request: " + e.getMessage()));
        }
    }
}
