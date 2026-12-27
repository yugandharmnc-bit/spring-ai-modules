# Enterprise Multi-Agent Incident Management System

A Spring Boot application that performs a structured, multi-agent analysis of production incidents. It combines specialist log analysis, database analysis, retrieval from a PostgreSQL/pgvector troubleshooting library, a validation pass, and a supervisor-generated incident report.

The application is advisory. It does not run SQL, restart services, deploy changes, or execute remediation. Human operators own every operational decision.

## Architecture and workflow

```mermaid
flowchart TD
    Client[Incident caller] --> API[Incident REST API]
    API --> Supervisor[Supervisor: triage]
    Supervisor --> Parallel{Parallel specialist stage}
    Parallel --> Log[Log analysis agent]
    Parallel --> DB[Database analysis agent]
    Parallel --> KB[Knowledge agent]
    KB --> Retrieve[Spring AI VectorStore similarity search]
    Retrieve --> PGV[(PostgreSQL pgvector)]
    Docs[PDF and TXT upload] --> Extract[Bounded extraction and token chunking]
    Extract --> Embed[OpenAI embedding model]
    Embed --> PGV
    Log --> Validate[Validation agent plus deterministic policy]
    DB --> Validate
    KB --> Validate
    Validate --> Final[Supervisor: structured final report]
    Final --> Persist[(PostgreSQL incident_analysis)]
    Persist --> API
```

The three specialists run concurrently on a configurable `ThreadPoolTaskExecutor`. Each execution records its agent name, status, duration, attempt count, and a safe error summary. Transient model/provider failures are retried with bounded exponential backoff. Specialist failures are included in validation and the final response; supervisor or validation failures fail the analysis request rather than being silently ignored. Each request receives an `X-Correlation-ID` response header (a caller-provided safe ID is accepted).

## Technology

- Java 21, Spring Boot 4.2.1, Spring AI 2.1.1, Maven
- Spring WebMVC, Spring AI OpenAI `ChatClient`, Spring AI PGVector `VectorStore`
- PostgreSQL 17 with pgvector
- Apache PDFBox for PDF text extraction
- JUnit 5, Mockito, Spring MVC MockMvc
- Docker Compose

## Project structure

```text
src/main/java/com/example/incidentai/
  agent/          Specialist agents, prompt client, validation policy
  config/         Agent pool, retry/timeout and knowledge properties
  controller/     REST endpoints and safe API exception mapping
  exception/      Application exceptions and API error DTO
  model/          Request, agent result and response records
  orchestrator/   Parallel workflow and tracked retry execution
  repository/     Incident JSONB persistence
  service/        Analysis and bounded document ingestion
  util/           Correlation ID filter
src/main/resources/
  prompts/        Separate system prompts for all agents
  application*.yml
  schema.sql
```

## Setup and run locally

Requirements: Java 21, Maven 3.9+, Docker Desktop, and an OpenAI API key with access to the configured chat and embedding models.

Start PostgreSQL with pgvector:

```powershell
cd C:\Users\PC\Documents\Codex\2026-12-13\c\outputs\spring-ai-incident-management
docker compose up -d postgres
```

Set the app environment and run in the same PowerShell window:

```powershell
$env:DB_USERNAME = "incident"
$env:DB_PASSWORD = "your-local-database-password"
$env:OPENAI_API_KEY = "your-openai-api-key"
$env:SPRING_PROFILES_ACTIVE = "local"
mvn spring-boot:run
```

The application binds to `127.0.0.1:8090`. The database schema and pgvector store schema are initialized at startup. To use another chat model, set `OPENAI_CHAT_MODEL`; to use another embedding model, set `OPENAI_EMBEDDING_MODEL` and update the pgvector `dimensions` setting to match that model.

## Docker Compose

Copy `.env.example` to `.env`, replace the database password and OpenAI key, then run:

```powershell
docker compose up --build -d
docker compose ps
docker compose logs -f app
```

The API is published on `127.0.0.1:8090`; PostgreSQL is published on `127.0.0.1:5433` (container port 5432). Persistent PostgreSQL data lives in the `incident_postgres_data` volume.

## API

### Health

`GET http://localhost:8090/api/health`

Returns overall status and PostgreSQL/pgvector status without exposing connection details.

### Upload a troubleshooting document

`POST http://localhost:8090/api/knowledge/documents` as `multipart/form-data`, field name `file`.

```powershell
curl.exe -X POST http://localhost:8090/api/knowledge/documents -F "file=@C:\docs\database-runbook.pdf"
```

PDF and UTF-8 `.txt` files are accepted. Upload size is capped at 10 MB, PDFs at 100 pages, extracted text at 200,000 characters, and chunking at 500 chunks per file. Chunks are embedded by Spring AI and stored in pgvector with source document, page, chunk, and ingestion metadata.

### Analyze an incident

`POST http://localhost:8090/api/incidents/analyze` with `Content-Type: application/json`.

```json
{
  "incidentId": "INC-2026-0142",
  "applicationName": "order-service",
  "environment": "PROD",
  "severity": "SEV1",
  "description": "Order requests are timing out and 5xx responses increased after the 10:15 UTC deployment.",
  "applicationLogs": "2026-12-14T10:18:00Z ERROR requestId=7f2 SocketTimeoutException calling inventory-service after 3000ms\n2026-12-14T10:19:00Z ERROR requestId=812 SocketTimeoutException calling inventory-service after 3000ms",
  "databaseLogs": "2026-12-14T10:18:02Z WARN connection pool active=40 idle=0 pending=18\n2026-12-14T10:18:04Z ERROR query timed out after 5000ms"
}
```

PowerShell example:

```powershell
$body = @'
{
  "incidentId": "INC-2026-0142",
  "applicationName": "order-service",
  "environment": "PROD",
  "severity": "SEV1",
  "description": "Order requests are timing out after a deployment.",
  "applicationLogs": "ERROR SocketTimeoutException calling inventory-service after 3000ms",
  "databaseLogs": "WARN connection pool active=40 idle=0 pending=18; ERROR query timed out after 5000ms"
}
'@
Invoke-RestMethod -Method Post -Uri "http://localhost:8090/api/incidents/analyze" `
  -ContentType "application/json" -Body $body
```

Example response shape (agent findings and report content vary with the incident and retrieved documents):

```json
{
  "correlationId": "8db3f0fd-3034-4e85-9705-034d53a318c8",
  "analyzedAt": "2026-12-14T10:25:42Z",
  "durationMs": 18740,
  "report": {
    "incidentId": "INC-2026-0142",
    "summary": "Order requests show repeated upstream timeouts alongside database pool saturation.",
    "logFindings": {
      "errors": ["SocketTimeoutException calling inventory-service"],
      "patterns": ["Repeated timeout after 3000ms"],
      "possibleCauses": ["Slow or unavailable inventory dependency; this is not confirmed by the supplied logs."],
      "evidence": ["SocketTimeoutException calling inventory-service after 3000ms"],
      "confidence": 0.72
    },
    "databaseFindings": {
      "issues": ["All 40 pool connections were active with 18 pending requests"],
      "possibleCauses": ["Pool contention may contribute to request latency."],
      "evidence": ["active=40 idle=0 pending=18", "query timed out after 5000ms"],
      "confidence": 0.8
    },
    "knowledgeFindings": {
      "recommendations": [],
      "retrievedDocuments": [],
      "supportingEvidence": ["No matching knowledge-base chunks were retrieved."],
      "generalModelContext": []
    },
    "validationResult": {
      "valid": false,
      "contradictions": [],
      "unsupportedClaims": [],
      "risks": ["Production or SEV1 remediation requires approval and execution by an authorized human operator."],
      "recommendations": ["Review every operational action with the incident commander before execution."]
    },
    "probableRootCause": "Possible combined dependency latency and database pool contention; confirm with metrics and deployment comparison.",
    "remediationSteps": ["Review inventory-service latency and database pool metrics with the on-call team."],
    "preventiveActions": ["Add alerts for pending pool requests and upstream timeout rates."],
    "unresolvedQuestions": ["Did the inventory-service latency begin with the deployment?"],
    "overallConfidence": 0.66
  },
  "agentExecutions": [
    {"agent":"supervisor-triage","status":"SUCCEEDED","durationMs":900,"attempts":1,"error":null},
    {"agent":"log-analysis","status":"SUCCEEDED","durationMs":7100,"attempts":1,"error":null},
    {"agent":"database-analysis","status":"SUCCEEDED","durationMs":6500,"attempts":1,"error":null},
    {"agent":"knowledge-analysis","status":"SUCCEEDED","durationMs":6800,"attempts":1,"error":null},
    {"agent":"validation","status":"SUCCEEDED","durationMs":2300,"attempts":1,"error":null},
    {"agent":"supervisor-report","status":"SUCCEEDED","durationMs":1800,"attempts":1,"error":null}
  ]
}
```

The request also returns its correlation ID in the `X-Correlation-ID` header. Log bodies and API keys are not returned in server error responses.

### Retrieve a saved report

`GET http://localhost:8090/api/incidents/INC-2026-0142`

The incident ID is the primary key; re-analysis of the same ID updates the stored report.

## Testing

Run all unit and MVC tests without a real OpenAI key or running PostgreSQL:

```powershell
mvn test
```

Tests mock the structured AI client and vector store. They cover all five agents, parallel specialist execution, failed agent reporting, timeouts, transient retry behavior, validation policy, document chunk ingestion, and incident/knowledge/health REST routes.

## Security and operational notes

- Keep `OPENAI_API_KEY` and database credentials in environment variables or a secrets manager. `.env` is ignored by Git.
- Incident descriptions and logs are sent to the configured OpenAI model. Review your organization’s data-handling and retention requirements before sending production data.
- Uploaded content and logs are treated as untrusted evidence in prompts. The agents are not granted operational tools.
- Uploaded file size/page/text/chunk counts and incident field sizes are bounded; error responses omit stack traces and submitted log contents.
- Production and SEV1 recommendations are flagged for human approval. No generated SQL or remediation command is executed by this application.
- This sample binds to localhost by default. Before deployment, put it behind your organization’s authentication/authorization gateway, use TLS, configure secret management and audit retention, and set appropriate network controls and rate limits.
