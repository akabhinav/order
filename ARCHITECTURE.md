# HyperOrder System Architecture

## Overview

This document provides a detailed technical architecture of the HyperOrder system.

## System Design

### High-Level Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                      Load Balancer                          │
│                     (HAProxy/Nginx)                         │
└───────────────┬─────────────────────────────────────────────┘
                │
    ┌───────────┼───────────┬───────────┬───────────┐
    │           │           │           │           │
┌───▼───┐   ┌──▼────┐  ┌──▼────┐  ┌──▼────┐  ┌──▼────┐
│ App 1 │   │ App 2 │  │ App 3 │  │ App 4 │  │App N  │
│ Node  │   │ Node  │  │ Node  │  │ Node  │  │ Node  │
└───┬───┘   └───┬───┘  └───┬───┘  └───┬───┘  └───┬───┘
    │           │           │           │           │
    └───────────┼───────────┴───────────┴───────────┘
                │
    ┌───────────┼──────────────────────┐
    │           │                      │
┌───▼──────┐ ┌─▼───────┐        ┌────▼────┐
│PostgreSQL│ │  Redis  │        │  Kafka  │
│ Primary  │ │ Cluster │        │ Cluster │
│+ Replicas│ │         │        │ (Optional)
└──────────┘ └─────────┘        └─────────┘
```

## Core Components

### 1. Application Layer

#### Virtual Threads Architecture
- **Java 21 Virtual Threads** (Project Loom)
- Lightweight threads (< 1KB memory each)
- Supports 100,000+ concurrent connections
- No need for reactive programming complexity

```java
// Tomcat configured with virtual threads
Executors.newVirtualThreadPerTaskExecutor()

// Each HTTP request handled by virtual thread
// Each async operation uses virtual thread
```

#### Order Service
**Responsibilities:**
- Order creation orchestration
- Order status management
- Order queries and searches
- Order cancellation

**Key Features:**
- Idempotency using Redis
- Optimistic locking for concurrent updates
- Event-driven architecture
- Async payment processing

**Flow:**
1. Validate request
2. Check idempotency
3. Validate products
4. Reserve inventory (optimistic lock)
5. Authorize payment
6. Create order
7. Commit inventory
8. Publish events
9. Return response

#### Inventory Service
**Responsibilities:**
- Inventory reservation
- Inventory release
- Inventory commitment
- Auto-expiry of reservations

**Concurrency Control:**
- Optimistic locking using `@Version`
- Automatic retry on conflicts
- Exponential backoff strategy
- Max 3 retry attempts

```java
@Lock(LockModeType.OPTIMISTIC)
Product findByIdWithOptimisticLock(UUID id);

// On conflict: OptimisticLockingFailureException
// Spring Retry handles automatic retry
```

#### Payment Service
**Responsibilities:**
- Payment authorization
- Payment capture
- Refund processing
- Idempotent operations

**Features:**
- Mock payment gateway integration
- Retry on transient failures
- Fraud detection hooks
- PCI compliance ready

### 2. Data Layer

#### PostgreSQL Database

**Schema Design:**
- **Orders**: Main order table with JSONB metadata
- **OrderItems**: Line items with cascade delete
- **Products**: Inventory with optimistic locking
- **InventoryReservations**: Temporary holds
- **OrderEvents**: Event sourcing log

**Indexes:**
```sql
-- High-performance indexes
CREATE INDEX idx_orders_customer_id ON orders(customer_id);
CREATE INDEX idx_orders_status ON orders(status);
CREATE INDEX idx_orders_created_at ON orders(created_at DESC);
CREATE INDEX idx_orders_metadata ON orders USING GIN(metadata);
```

**Partitioning Strategy:**
```sql
-- Partition orders by month
CREATE TABLE orders_2025_01 PARTITION OF orders
    FOR VALUES FROM ('2025-01-01') TO ('2025-02-01');
```

**Connection Pooling:**
- HikariCP with 500 connections per node
- Connection timeout: 10 seconds
- Idle timeout: 5 minutes
- Max lifetime: 30 minutes
- Leak detection enabled

**Replication:**
- Streaming replication (synchronous)
- Hot standby for failover
- 2-4 read replicas for read scaling
- Automatic failover with Patroni

#### Redis Cache

**Use Cases:**
1. **Idempotency Keys** (TTL: 24 hours)
2. **Product Catalog** (TTL: 1 hour)
3. **Customer Data** (TTL: 30 minutes)
4. **Rate Limiting Counters**
5. **Session Storage**

**Configuration:**
- Max memory: 2GB
- Eviction policy: allkeys-lru
- Connection pool: 200 active connections
- Cluster mode for production

### 3. Event-Driven Architecture

#### Domain Events
- **OrderCreatedEvent**
- **OrderConfirmedEvent**
- **OrderCancelledEvent**
- **PaymentAuthorizedEvent**
- **InventoryReservedEvent**

#### Event Sourcing
All events persisted to `order_events` table:
```json
{
  "eventId": "uuid",
  "eventType": "OrderCreated",
  "aggregateId": "order-uuid",
  "payload": {...},
  "timestamp": "2025-01-09T12:00:00Z"
}
```

#### Async Processing
- Virtual thread executor
- Fire-and-forget for non-critical events
- Kafka integration ready
- At-least-once delivery guarantee

## Performance Optimizations

### 1. Virtual Threads
- Replace platform threads (2MB each) with virtual threads (<1KB)
- Handle 100,000+ concurrent requests
- No thread pool configuration needed
- Automatic blocking operation handling

### 2. Connection Pooling
```
Pool Size Formula:
connections = (cores × 2) + effective_spindle_count

For 20K TPS:
500 connections/node × 20 nodes = 10,000 total
```

### 3. Optimistic Locking
```java
@Version
private Integer version;

// On concurrent update:
// 1. Read entity with version 1
// 2. Modify entity
// 3. Save entity (WHERE version = 1)
// 4. If version changed: OptimisticLockException
// 5. Retry transaction
```

### 4. Database Indexing
- B-tree indexes for equality/range queries
- GIN indexes for JSONB columns
- Partial indexes for filtered queries
- Covering indexes to avoid table lookups

### 5. Caching Strategy
```
Cache Hierarchy:
1. Application cache (in-memory)
2. Redis cache (distributed)
3. Database read replicas
4. Database primary
```

## Scalability

### Horizontal Scaling
- Stateless application nodes
- Load balancer distributes requests
- Shared PostgreSQL cluster
- Distributed Redis cache

### Database Scaling
- **Write scaling**: Partition by customer/time
- **Read scaling**: Read replicas (2-4 nodes)
- **Connection pooling**: PgBouncer
- **Sharding**: Customer-based sharding (future)

### Cache Scaling
- Redis cluster (3+ nodes)
- Consistent hashing
- Read-through / Write-through patterns
- Cache-aside for flexibility

## Reliability

### Fault Tolerance
1. **Retry Logic**
   - Exponential backoff
   - Max 3 attempts
   - Only for transient errors

2. **Circuit Breaker**
   - Prevents cascade failures
   - Auto-recovery
   - Fallback mechanisms

3. **Graceful Degradation**
   - Continue without cache
   - Queue writes for later
   - Return cached data

### Data Consistency
- **ACID Transactions**: All order operations
- **Optimistic Locking**: Inventory updates
- **Idempotency**: Duplicate prevention
- **Event Sourcing**: Audit trail

### High Availability
- **Application**: N+2 redundancy
- **Database**: Primary + Standby + Replicas
- **Cache**: Redis cluster (3 nodes)
- **Load Balancer**: Active-passive HA

## Monitoring

### Metrics
- **Application**: Order rate, latency, errors
- **Database**: Connections, query time, replication lag
- **Cache**: Hit rate, memory usage
- **System**: CPU, memory, disk I/O

### Logging
- Structured JSON logging
- Request/response logging
- Error logging with stack traces
- Audit logging for state changes

### Alerting
- High error rate (> 1%)
- High latency (P99 > 100ms)
- Database connection exhaustion
- Cache unavailability

## Security

### Authentication
- JWT tokens (1 hour expiry)
- Refresh tokens (7 days)
- Secure token storage
- Token revocation support

### Authorization
- Role-based access control (RBAC)
- Method-level security
- Resource-level permissions
- Audit logging

### Data Protection
- TLS 1.3 for transit
- AES-256 for rest
- Payment tokenization
- PII encryption

## Future Enhancements

1. **Kafka Integration**
   - Event streaming
   - Real-time analytics
   - Cross-service communication

2. **GraphQL API**
   - Flexible queries
   - Reduced over-fetching
   - Real-time subscriptions

3. **Multi-Region**
   - Global load balancing
   - Data replication
   - Edge caching

4. **AI/ML Features**
   - Fraud detection
   - Demand forecasting
   - Personalized recommendations
