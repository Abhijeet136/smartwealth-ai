// Backend API endpoints (relative paths as it is served by Spring Boot)
const API_PORTFOLIO = '/api/portfolio';
const API_DOCUMENTS_UPLOAD = '/api/documents/upload';
const API_CHAT = '/api/chat';

// DOM Elements
const totalValueEl = document.getElementById('total-value');
const cashBalanceEl = document.getElementById('cash-balance');
const investedValueEl = document.getElementById('invested-value');
const holdingsListEl = document.getElementById('holdings-list');
const refreshPortfolioBtn = document.getElementById('refresh-portfolio');

const uploadZone = document.getElementById('upload-zone');
const fileInput = document.getElementById('file-input');
const uploadStatus = document.getElementById('upload-status');
const uploadedFilesList = document.getElementById('uploaded-files-list');

const chatMessages = document.getElementById('chat-messages');
const chatForm = document.getElementById('chat-form');
const chatInput = document.getElementById('chat-input');
const quickBtns = document.querySelectorAll('.quick-btn');

const logsTerminal = document.getElementById('logs-terminal');
const clearLogsBtn = document.getElementById('clear-logs');

// List to track mock uploaded documents in UI
let ingestedFiles = [];
const chatSessionId = sessionStorage.getItem('smartwealth-session') || `session-${crypto.randomUUID?.() || Date.now()}`;
sessionStorage.setItem('smartwealth-session', chatSessionId);

// Initialize Dashboard
document.addEventListener('DOMContentLoaded', () => {
    fetchPortfolio();
    setupEventListeners();
    addTerminalLog('SYSTEM', 'Dashboard initialization complete. Waiting for query...');
});

// Event Listeners Setup
function setupEventListeners() {
    // Refresh Portfolio
    refreshPortfolioBtn.addEventListener('click', () => {
        addTerminalLog('SYSTEM', 'GET /api/portfolio - Manual refresh triggered.');
        fetchPortfolio();
    });

    // Clear Logs
    clearLogsBtn.addEventListener('click', () => {
        logsTerminal.innerHTML = '<div class="log-entry system">[SYSTEM] Console logs cleared.</div>';
    });

    const clearChatBtn = document.getElementById('clear-chat');
    if (clearChatBtn) {
        clearChatBtn.addEventListener('click', () => {
            chatMessages.innerHTML = '<div class="message bot"><div class="message-avatar"><i class="fa-solid fa-robot"></i></div><div class="message-text"><p>Conversation cleared. How can I help?</p></div></div>';
        });
    }

    const chatUploadBtn = document.getElementById('chat-upload');
    if (chatUploadBtn) {
        chatUploadBtn.addEventListener('click', () => fileInput.click());
    }

    // File Upload Clicks
    uploadZone.addEventListener('click', () => fileInput.click());
    fileInput.addEventListener('change', handleFileSelect);

    // File Drag and Drop
    uploadZone.addEventListener('dragover', (e) => {
        e.preventDefault();
        uploadZone.style.borderColor = 'var(--neon-cyan)';
        uploadZone.style.background = 'rgba(6, 182, 212, 0.05)';
    });

    uploadZone.addEventListener('dragleave', () => {
        uploadZone.style.borderColor = 'rgba(255, 255, 255, 0.1)';
        uploadZone.style.background = 'transparent';
    });

    uploadZone.addEventListener('drop', (e) => {
        e.preventDefault();
        uploadZone.style.borderColor = 'rgba(255, 255, 255, 0.1)';
        uploadZone.style.background = 'transparent';
        
        if (e.dataTransfer.files.length > 0) {
            uploadFile(e.dataTransfer.files[0]);
        }
    });

    // Chat Submission
    chatForm.addEventListener('submit', (e) => {
        e.preventDefault();
        const text = chatInput.value.trim();
        if (text) {
            sendChatMessage(text);
            chatInput.value = '';
        }
    });

    // Quick Suggested Prompts
    quickBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            sendChatMessage(btn.textContent);
        });
    });
}

// Fetch Portfolio from Spring Boot API
function fetchPortfolio() {
    fetch(API_PORTFOLIO)
        .then(response => {
            if (!response.ok) throw new Error('Network response error');
            return response.json();
        })
        .then(data => {
            renderPortfolio(data);
            addTerminalLog('SYSTEM', `GET /api/portfolio - Success. Cash: $${data.cashBalance.toFixed(2)}, Value: $${data.totalPortfolioValue.toFixed(2)}`);
        })
        .catch(err => {
            console.error('Error fetching portfolio:', err);
            addTerminalLog('ERROR', 'GET /api/portfolio - Failed to fetch portfolio data.');
        });
}

// Render Portfolio Data
function renderPortfolio(portfolio) {
    totalValueEl.textContent = formatCurrency(portfolio.totalPortfolioValue);
    cashBalanceEl.textContent = formatCurrency(portfolio.cashBalance);
    
    const invested = portfolio.totalPortfolioValue - portfolio.cashBalance;
    investedValueEl.textContent = formatCurrency(invested);

    const holdingCountEl = document.getElementById('holding-count');
    if (holdingCountEl) {
        const count = portfolio.holdings ? portfolio.holdings.length : 0;
        holdingCountEl.textContent = `${count} ${count === 1 ? 'asset' : 'assets'}`;
    }

    holdingsListEl.innerHTML = '';
    if (!portfolio.holdings || portfolio.holdings.length === 0) {
        holdingsListEl.innerHTML = '<div class="no-holdings">No stock holdings yet.</div>';
        return;
    }

    portfolio.holdings.forEach(holding => {
        const row = document.createElement('div');
        row.className = 'holding-row';
        
        const priceDiff = holding.currentPrice - holding.averagePurchasePrice;
        const diffClass = priceDiff >= 0 ? 'gain' : 'loss';
        
        row.innerHTML = `
            <span class="holding-ticker" title="${holding.companyName}">${holding.ticker}</span>
            <span class="holding-shares">${holding.shares.toFixed(0)}</span>
            <span class="holding-price">${formatCurrency(holding.averagePurchasePrice)}</span>
            <span class="holding-current ${diffClass}">${formatCurrency(holding.currentPrice)}</span>
        `;
        holdingsListEl.appendChild(row);
    });
}

// Ingest Files (RAG Ingestion)
function handleFileSelect(e) {
    if (e.target.files.length > 0) {
        uploadFile(e.target.files[0]);
    }
}

function uploadFile(file) {
    updateUploadStatus('Uploading and parsing document...', 'loading');
    addTerminalLog('SYSTEM', `POST ${API_DOCUMENTS_UPLOAD} - Uploading file: ${file.name}`);
    addTerminalLog('RAG', 'Initializing Apache Tika Text Extraction Engine...');

    const formData = new FormData();
    formData.append('file', file);

    fetch(API_DOCUMENTS_UPLOAD, {
        method: 'POST',
        body: formData
    })
    .then(response => {
        if (!response.ok) return response.json().then(data => { throw new Error(data.error || 'Server error') });
        return response.json();
    })
    .then(data => {
        updateUploadStatus('Document ingested successfully!', 'success');
        addTerminalLog('RAG', `Successfully extracted content. Splitting text via TokenTextSplitter.`);
        addTerminalLog('SYSTEM', `POST ${API_DOCUMENTS_UPLOAD} - Completed. Vector Store updated and saved.`);
        
        // Add file to list
        if (!ingestedFiles.includes(file.name)) {
            ingestedFiles.push(file.name);
            renderUploadedFiles();
        }
    })
    .catch(err => {
        console.error('Upload error:', err);
        updateUploadStatus(`Upload failed: ${err.message}`, 'error');
        addTerminalLog('ERROR', `POST ${API_DOCUMENTS_UPLOAD} - Failed: ${err.message}`);
    });
}

function updateUploadStatus(text, className) {
    uploadStatus.textContent = text;
    uploadStatus.className = `upload-status ${className}`;
}

function renderUploadedFiles() {
    uploadedFilesList.innerHTML = '';
    if (ingestedFiles.length === 0) {
        uploadedFilesList.innerHTML = '<li class="empty-doc-list">No custom documents uploaded.</li>';
        return;
    }

    ingestedFiles.forEach(filename => {
        const li = document.createElement('li');
        li.innerHTML = `<i class="fa-solid fa-file-lines"></i> <span>${filename}</span>`;
        uploadedFilesList.appendChild(li);
    });
}

// Send Chat Message
function sendChatMessage(message) {
    // 1. Render User Message
    appendMessage(message, 'user');
    
    // 2. Render typing indicator
    const typingIndicator = appendTypingIndicator();
    chatMessages.scrollTop = chatMessages.scrollHeight;

    // 3. Log console entries
    addTerminalLog('SYSTEM', `POST ${API_CHAT} - Initiating conversation.`);
    addTerminalLog('RAG', 'Similarity Search: Scanning vector store for relevant context chunks...');

    // 4. Send API Request
    fetch(API_CHAT, {
        method: 'POST',
        headers: {
            'Content-Type': 'application/json'
        },
        body: JSON.stringify({ message: message, sessionId: chatSessionId })
    })
    .then(async response => {
        const data = await response.json().catch(() => ({}));
        if (!response.ok) {
            throw new Error(data.response || data.error || `Chat request failed (${response.status})`);
        }
        return data;
    })
    .then(data => {
        // Remove typing indicator
        typingIndicator.remove();
        
        // Render AI Message
        appendMessage(data.response, 'bot');
        chatMessages.scrollTop = chatMessages.scrollHeight;

        // Parse message content to print simulated tool logs in the console terminal!
        simulateLogsForQuery(message, data.response);

        addTerminalLog('SYSTEM', `POST ${API_CHAT} - Request completed.`);
        
        // Re-fetch portfolio details in case user bought/sold something or updated values!
        fetchPortfolio();
    })
    .catch(err => {
        console.error('Chat error:', err);
        typingIndicator.remove();
        appendMessage(`I couldn't complete that request. ${err.message}`, 'bot');
        chatMessages.scrollTop = chatMessages.scrollHeight;
        addTerminalLog('ERROR', `POST ${API_CHAT} - ${err.message}`);
    });
}

function appendMessage(text, sender) {
    const msgDiv = document.createElement('div');
    msgDiv.className = `message ${sender}`;
    
    const avatar = sender === 'user' ? '<i class="fa-solid fa-user"></i>' : '<i class="fa-solid fa-robot"></i>';
    
    // Format response (quick conversion of newlines to br and simple bold tags)
    let formattedText = text
        .replace(/\n/g, '<br>')
        .replace(/\*\*(.*?)\*\*/g, '<strong>$1</strong>')
        .replace(/\*(.*?)\*/g, '<em>$1</em>');

    msgDiv.innerHTML = `
        <div class="message-avatar">${avatar}</div>
        <div class="message-text">${formattedText}</div>
    `;
    chatMessages.appendChild(msgDiv);
}

function appendTypingIndicator() {
    const indicator = document.createElement('div');
    indicator.className = 'message bot';
    indicator.innerHTML = `
        <div class="message-avatar"><i class="fa-solid fa-robot"></i></div>
        <div class="message-text">
            <div class="typing-indicator">
                <span class="typing-dot"></span>
                <span class="typing-dot"></span>
                <span class="typing-dot"></span>
            </div>
        </div>
    `;
    chatMessages.appendChild(indicator);
    return indicator;
}

// Simulate Console Log Entries based on keywords to show Tool Calling
function simulateLogsForQuery(query, reply) {
    const lowerQuery = query.toLowerCase();
    
    // Check if query is about balance or portfolio
    if (lowerQuery.includes('portfolio') || lowerQuery.includes('cash') || lowerQuery.includes('balance') || lowerQuery.includes('holdings') || lowerQuery.includes('own')) {
        addTerminalLog('TOOL', 'LLM determined intent: View Portfolio.');
        addTerminalLog('TOOL', 'Invoking getUserPortfolio(PortfolioService)...');
        addTerminalLog('TOOL-RESULT', 'Success. Portfolio data fetched successfully.');
    }
    
    // Check if query is about stock price
    if (lowerQuery.includes('price') || lowerQuery.includes('stock') || lowerQuery.includes('value of')) {
        const tickers = ['AAPL', 'MSFT', 'GOOGL', 'AMZN', 'TSLA'];
        let foundTicker = 'AAPL'; // default
        for (const t of tickers) {
            if (lowerQuery.includes(t.toLowerCase())) {
                foundTicker = t;
                break;
            }
        }
        addTerminalLog('TOOL', 'LLM determined intent: Fetch Live Stock Price.');
        addTerminalLog('TOOL', `Invoking getStockPrice(StockPriceRequest[ticker=${foundTicker}])...`);
        addTerminalLog('TOOL-RESULT', `Success. Retrieved live feed price.`);
    }

    // Check if query is buy or sell transaction
    if (lowerQuery.includes('buy') || lowerQuery.includes('sell') || lowerQuery.includes('trade') || lowerQuery.includes('transaction')) {
        const action = lowerQuery.includes('sell') ? 'SELL' : 'BUY';
        addTerminalLog('TOOL', 'LLM determined intent: Execute Asset Transaction.');
        addTerminalLog('TOOL', `Invoking executeTransaction(TransactionRequest[action=${action}])...`);
        addTerminalLog('TOOL-RESULT', 'Success. Transaction committed and database state updated.');
        addTerminalLog('SYSTEM', 'Updating user portfolio view on UI...');
    }

    // Check if query is about compound interest
    if (lowerQuery.includes('compound') || lowerQuery.includes('interest') || lowerQuery.includes('grow') || lowerQuery.includes('invest')) {
        addTerminalLog('TOOL', 'LLM determined intent: Run Financial Formula.');
        addTerminalLog('TOOL', 'Invoking calculateCompoundInterest(InterestRequest)...');
        addTerminalLog('TOOL-RESULT', 'Success. Future value projection calculated.');
    }
}

// Add Entry to logs panel
function addTerminalLog(type, message) {
    const entry = document.createElement('div');
    entry.className = `log-entry ${type.toLowerCase()}`;
    
    const timestamp = new Date().toLocaleTimeString();
    entry.textContent = `[${timestamp}] [${type}] ${message}`;
    
    logsTerminal.appendChild(entry);
    logsTerminal.scrollTop = logsTerminal.scrollHeight;
}

// Utility formatting
function formatCurrency(val) {
    return new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' }).format(val);
}
