# SmartWealth-AI

[![Java](https://img.shields.io/badge/Java-17-orange)](https://www.oracle.com/java/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.5.5-brightgreen)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-1.1.8-blue)](https://spring.io/projects/spring-ai)
[![License](https://img.shields.io/badge/license-MIT-green)](#license)

SmartWealth-AI is an AI-powered personal wealth advisory application built with Java, Spring Boot, Spring AI, Google Gemini, Apache Tika, and a vector-based retrieval system. It combines conversational financial guidance with portfolio tracking, document-aware answers, compound-interest calculations, and simulated stock transactions.

**Repository:** https://github.com/Abhijeet136/smartwealth-ai

## Project Idea

Users receive investment guidance in a natural chat interface instead of searching across portfolios and financial documents separately. SmartWealth-AI:

- Reviews the user's current holdings and cash balance.
- Answers questions using relevant content retrieved from uploaded documents.
- Performs portfolio lookups and simulated BUY/SELL operations.
- Calculates compound-interest projections.
- Presents portfolio and conversation activity in a single dashboard.

> **Disclaimer:** This project is for educational and demonstration purposes only. It uses mock prices and does not provide real financial advice or place real trades.

## Features

- Session-aware chat powered by Google Gemini.
- Retrieval-Augmented Generation (RAG) for PDF, TXT, and Markdown documents.
- Document text extraction with Apache Tika.
- Chunked document embeddings stored in a local `SimpleVectorStore`.
- Stateful conversation memory.
- AI tool calling for:
  - Reading the portfolio.
  - Retrieving mock stock prices.
  - Executing simulated buy/sell transactions.
  - Calculating compound interest.
- Responsive Spring-served web interface.
- Persistent mock portfolio and vector-store state.

## Architecture

```text
Browser / HTML / CSS / JavaScript
              |
              v
Spring Boot REST APIs
  |          |          |
  |          |          +--> PortfolioService
  |          |                    |
  |          |                    +--> Mock prices and portfolio.json
  |
  |          +--> DocumentService
  |                    |
  |                    +--> Apache Tika -> Text chunks -> Embeddings
  |                                             |
  +--> ChatController -----------------------------+
                         |
                         +--> ChatMemoryRepository
                         +--> Gemini Chat Model
                         +--> Registered AI tools
```

## Tech Stack

| Area | Technology |
|---|---|
| Backend | Java 17, Spring Boot 3.5.5 |
| AI integration | Spring AI 1.1.8, Google Gemini |
| Embeddings | Google Generative AI Embedding Model |
| RAG | Spring AI `SimpleVectorStore`, custom text splitter |
| Document parsing | Apache Tika |
| Frontend | HTML, CSS, Vanilla JavaScript |
| Persistence | Local JSON files |
| Build tool | Maven |

## Supported API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/portfolio` | Returns cash, holdings, and total portfolio value |
| `POST` | `/api/documents/upload` | Uploads and ingests a PDF, TXT, or MD file |
| `POST` | `/api/chat` | Sends a user message with an optional session ID |

Example chat request:

```json
{
  "message": "Review my portfolio and suggest the next step",
  "sessionId": "demo-session"
}
```

## Getting Started

### Prerequisites

- Java 17 or later
- Maven 3.9+ or the included Maven wrapper
- A Google Gemini API key

### 1. Clone the Repository

```bash
git clone https://github.com/Abhijeet136/smartwealth-ai.git
cd smartwealth-ai
```

### 2. Configure the API Key

Set `GOOGLE_API_KEY` in your terminal or environment:

**Windows PowerShell**

```powershell
$env:GOOGLE_API_KEY="your-google-api-key"
```

**macOS/Linux**

```bash
export GOOGLE_API_KEY="your-google-api-key"
```

Do not commit your real API key.

### 3. Run the Application

**Windows**

```powershell
.\mvnw.cmd spring-boot:run
```

**macOS/Linux**

```bash
./mvnw spring-boot:run
```

Open http://localhost:8081.

## How It Works

1. A user submits a chat message or uploads a financial document.
2. The document service extracts and chunks text with Apache Tika.
3. Spring AI generates embeddings and stores document chunks locally.
4. The chat service performs similarity search and adds relevant chunks to the Gemini prompt.
5. Gemini can call registered Java functions for portfolio, transaction, price, and compound-interest operations.
6. Conversation history is stored by conversation/session ID.

## Project Structure

```text
src/main/java/com/smartwealth/ai/
  config/        Gemini, vector store, and AI tool configuration
  controller/    REST controllers
  model/         Portfolio and chat request/response models
  service/       Portfolio and document business logic
  splitter/      Document text splitting logic
src/main/resources/
  static/        HTML, CSS, and JavaScript frontend
  application.properties
```

## Testing

Run the Spring Boot test suite:

```bash
./mvnw test
```

On Windows:

```powershell
.\mvnw.cmd test
```

## Roadmap

- Replace mock stock prices with a live market-data API.
- Add real authentication and per-user portfolio isolation.
- Add broker/transaction safeguards and audit logs.
- Replace local JSON/vector storage with a database and managed vector store.
- Add automated unit and integration tests.
- Deploy with Docker and a cloud platform.

## Security Notes

- Keep `GOOGLE_API_KEY` in an environment variable.
- The current portfolio service is a local demonstration and is not suitable for real financial transactions.
- Add authentication and authorization before exposing the application publicly.

## License

MIT License. See the [LICENSE](LICENSE) file for details.
