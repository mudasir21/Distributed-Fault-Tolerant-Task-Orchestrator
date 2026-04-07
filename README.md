<!-- # Project Workflow: Distributed Fault-Tolerant Task Orchestrator -->
# Project Workflow

This project is a distributed background job processing engine. It provides a highly reliable architecture for applications that need to offload heavy, time-consuming tasks (like processing payments, generating AI inferences, or mass-emailing) seamlessly into the background without making the user wait. 

## What it does
- **Load Balances Work:** It accepts sudden bursts of tasks and evenly distributes them across a fleet of multi-threaded worker nodes using Redis Streams.
- **Tolerates Failures:** If a task mathematically fails or an external system crashes, it catches the failure and intelligently retries using a **Truncated Binary Exponential Backoff Algorithm (with Jitter)**. 
  - `Next Retry Wait = (Base Delay × 2^RetryCount) + Random Jitter(0-500ms)`. 
  - This algorithm spaces out failing tasks aggressively to prevent crashing external APIs further, while the random jitter stagger prevents a "thundering herd" bottleneck effect.
- **Self-Heals:** If a server literally loses power mid-task, an automated Watchdog scanner locates the orphaned task and securely hands it over to a healthy server.
- **Streams Live Telemetry:** Provides a highly dynamic React dashboard that consumes Server-Sent Events (SSE) to paint a live picture of queue depths, dead-letters, and active worker load-distribution.


## Give it a try!
Requirements:
* **Docker Desktop** (Must be open and running in the background)
* **Java 21** (or higher)
* **Node.js 20** (or higher)


Since this is a distributed system, you must start the three core pillars of the application simultaneously in separate terminals.

### Step 1: Start the Infrastructure 

```bash
docker compose up -d
```
*This spins up PostgreSQL (for permanent data safety) and Redis (for network high-speed queuing).*

### Step 2: Start the Engine (Worker Node)

```bash
cd orchestrator-backend
.\mvnw.cmd spring-boot:run
```
*(Leave this terminal running. To simulate a horizontally distributed network and see multiple workers sharing the load, open a second terminal and run `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"`).*

### Step 3: Start the Dashboard
Open a new terminal, navigate into the dashboard folder, and start the React application:
```bash
cd orchestrator-dashboard
npm run dev
```


Open your web browser and navigate to your localhost.
<!-- 👉 **[http://localhost:5173](http://localhost:5173)** -->

*You will instantly see the dashboard connect to the backend system. Use the Control Center buttons to inject heavy traffic into the queue and watch the worker nodes digest the load in real-time!*


Live version coming soon!