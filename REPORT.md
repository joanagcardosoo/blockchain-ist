# BlockchainIST - Technical report

## 1. Context and objective

BlockchainIST is a permissioned digital currency prototype developed for Distributed Systems at Instituto Superior Técnico in 2025/2026. The project is inspired by Hyperledger Fabric, but deliberately uses a simpler order-execute architecture and a central ordering service.

Users belong to known organizations and own wallets. They can create and delete wallets, query balances and transfer currency between wallets. The application must enforce wallet ownership, prevent invalid balance changes and maintain a coherent view of the transaction history across nodes.

The implementation was developed in three incremental stages: a basic client-server system, replicated nodes with totally ordered blocks, and an extension for causal ordering and digital signatures. This report describes the final submission and distinguishes the fault-tolerance work introduced in the second stage from the trust assumptions of the third.

## 2. System architecture

```mermaid
flowchart TD
    C[CLI clients]
    N1[Node A]
    N2[Node B]
    N3[Node C]
    S[Central sequencer]
    C <-->|gRPC| N1
    C <-->|gRPC| N2
    C <-->|gRPC| N3
    N1 <-->|Transactions and blocks| S
    N2 <-->|Transactions and blocks| S
    N3 <-->|Transactions and blocks| S
```

The client receives commands and sends requests to a selected node. Each node is a gRPC server for clients and a gRPC client of the sequencer. It holds a local copy of the wallet state and ledger; clients do not need to contact the sequencer directly.

The sequencer provides a shared order for transactions. It groups operations into blocks, which nodes retrieve and apply locally. There is no direct communication between nodes, and the shared Protocol Buffers contract defines messages and remote operations.

## 3. Ordering, replication and availability

### 3.1 Total ordering and block formation

The sequencer assigns increasing sequence numbers to transactions as it receives them. It keeps an open block and a list of completed blocks. A block closes when its configured maximum size is reached or its timer expires; empty blocks are not emitted.

Batching avoids distributing each transaction separately, but waiting for a block adds latency. The configurable size and time limits balance these competing concerns. The default configuration uses four transactions or five seconds.

Nodes retrieve completed blocks by index. When the next block is not ready, the request waits for it instead of repeatedly polling in a busy loop. Nodes use the shared order to apply transactions consistently. Creation and deletion of wallets continue to rely on total ordering in the final stage.

### 3.2 Node recovery and client-side fault tolerance

A new or restarted node reconstructs its state using the completed blocks available from the sequencer before serving client requests. This avoids requiring a persistent local wallet database.

In the second delivery, the client was extended to deal with silent node failures and delayed responses. The client uses deadlines that account for configured artificial delays, and can retry a request through another known node when a node is unavailable or a deadline expires. Both blocking and callback-based non-blocking operations support failure handling.

Artificial request delays are carried in gRPC metadata rather than the application message body, keeping the testing mechanism separate from the wallet operation itself.

The third delivery assumes one active node per organization, and cross-node failover is therefore not a general availability guarantee for that final configuration. The sequencer itself is not replicated.

### 3.3 Causal ordering and optimistic execution

Waiting for global ordering is not always necessary for a transfer to be processed. The final extension allows eligible transfers to execute locally before the corresponding block is delivered. Related operations still require a consistent causal order.

The node tracks pending modifications to wallets and coordinates overlapping transfers. A transaction identifier helps distinguish an already locally executed transfer from a new one when blocks arrive. Operations whose local outcome is uncertain, such as those involving a missing wallet, insufficient funds or a wallet awaiting deletion, fall back to the globally ordered path.

Read-write locks coordinate concurrent access to shared node state. This design aims to reduce response latency without abandoning the ordering constraints needed for correctly related operations.

## 4. Cryptographic security and authorization

### 4.1 Transaction authenticity and integrity

The client signs state-changing transaction messages using RSA with SHA-256. Nodes load the corresponding public keys and verify signatures before accepting client transactions. This provides integrity and evidence of origin relative to the configured key identities; it does not encrypt transmitted information.

Signature handling is implemented in the client and node cryptographic utilities and integrated into the RPC services.

### 4.2 Signed blocks

The sequencer signs completed blocks with its own private key. Nodes verify the sequencer's signature before applying a received block. Transaction signatures and block signatures address different responsibilities: the former authenticate client requests, while the latter authenticate the ordering service's output.

### 4.3 Organization and wallet authorization

The final implementation loads an organization-to-user mapping and checks whether a user belongs to the organization represented by the contacted node. Wallet operations additionally enforce application constraints such as ownership and valid balances.

These checks supplement digital signatures; proving possession of a configured signing key does not by itself establish permission to perform every operation.

## 5. Verification

The repository includes 20 input/output scenarios driven by a shell script. These exercise wallet creation and deletion, transfers, balance queries and rejection of invalid operations. The initial four scenarios and the initial project scaffold originate from the course; the group extended the test suite.

The submission reports describe the completed requirements and implementation approach. They are retained as historical records. The regression suite is not a comprehensive security audit, formal consistency proof or performance benchmark, and all 20 regression scenarios passed on 23 December 2026 in Ubuntu 22.04 under WSL.

## 6. Scope and limitations

- The centralized sequencer is a single point of dependence; this is not a decentralized consensus protocol.
- The prototype assumes trusted clients and pre-distributed keys. It does not implement a production membership service or certificate infrastructure.
- Client-node and node-sequencer communication uses plaintext gRPC. Secure transport and client login are outside the assignment's scope; signatures do not provide confidentiality.
- The portfolio version generates fresh local demonstration keys and excludes key files from version control. These keys are intended only for the local prototype.
- The implementation is intended for isolated local experimentation, not a public-facing financial service.

## 7. My Contributions

This project was developed collaboratively by Joana Cardoso, Chloé Romão and João Carvalho. My work focused on reliable RPC communication and cryptographic security across the distributed system.

- **Asynchronous communication:** implemented non-blocking gRPC operations and response callbacks in the client.
- **RPC metadata:** integrated request-delay metadata with server interceptors, separating delay control from application messages.
- **Client-side resilience:** developed dynamic deadlines, failure handling and automatic retry through alternative nodes for the replication stage.
- **Transaction security:** implemented RSA-based digital signing in the client and signature verification in the node's request handling.
- **Block integrity:** implemented signing of completed blocks in the sequencer and verification of block signatures by receiving nodes.
- **Technical documentation and integration:** contributed to the submission reports and refinement of the distributed components.

## References

- [Official BlockchainIST assignment](https://github.com/tecnico-distsys/BlockchainIST-2026/blob/master/blockchainIST.md).
- Androulaki et al., [Hyperledger Fabric: A Distributed Operating System for Permissioned Blockchains](https://doi.org/10.1145/3190508.3190538), EuroSys 2018.
- Guerraoui et al., [The Consensus Number of a Cryptocurrency](https://doi.org/10.1145/3293611.3331589), PODC 2019.

