# BlockchainIST

A permissioned blockchain prototype for a distributed digital currency, developed for **Distributed Systems at Instituto Superior Técnico (2025/2026)**.

Inspired by Hyperledger Fabric, BlockchainIST separates transaction ordering from execution. Clients interact with replicated nodes using gRPC, while a central sequencer orders transactions into blocks. Nodes maintain local copies of the ledger and wallet state.

The final implementation combines concurrent request processing, causal ordering for selected transfers, digitally signed transactions and blocks, and organization-based authorization.

## Features

- Wallet creation, deletion, balance queries and transfers.
- Replicated nodes and block-based transaction ordering.
- Synchronous and asynchronous gRPC operations.
- Client-side deadlines and failover, developed in the replication stage.
- Dynamic node recovery by replaying completed blocks.
- Optimistic execution of eligible transfers in the final stage.
- RSA signatures with SHA-256 for transactions and sequencer blocks.
- Organization-based authorization and wallet ownership checks.
- Locally generated demonstration keys, excluded from version control.

## Architecture and repository guide

| Path | Responsibility |
| --- | --- |
| `client/` | Interactive terminal, gRPC calls and transaction signing |
| `node/` | Replicated state, authorization, signature verification, transaction execution and block delivery |
| `sequencer/` | Central transaction ordering, block formation and signing |
| `contract/` | Shared Protocol Buffers messages and gRPC service definitions |
| `tests/` | Input/output regression scenarios and shell test runner |
| `ReportE2.txt`, `ReportE3.txt` | Historical submission reports |
| [REPORT.md](REPORT.md) | Technical design, trade-offs and my contributions |
| [INSTALLATION.md](INSTALLATION.md) | Building, running and testing the prototype |

## My Contributions

My work focused on reliable distributed communication, fault tolerance and applied cryptography. See [My Contributions](REPORT.md#7-my-contributions) for a detailed account of my individual work.

## Getting started

The project uses Java 17, Maven, gRPC and Protocol Buffers. See [INSTALLATION.md](INSTALLATION.md) for the local setup.

The system is an academic prototype, not a production cryptocurrency or a decentralized consensus implementation. Its trust and security boundaries are discussed in [REPORT.md](REPORT.md).

## Project context

The [official assignment](https://github.com/tecnico-distsys/BlockchainIST-2026/blob/master/blockchainIST.md) defines three incremental stages of development: basic client-server operation, replicated block ordering, and causal ordering with cryptographic authentication.

Developed collaboratively by **Joana Cardoso, Chloé Romão and João Carvalho**, building on the course's starter code and test materials.

