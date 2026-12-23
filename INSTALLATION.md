# Installation and local verification

BlockchainIST is an academic prototype. Run it in an isolated local development environment only, never as a public-facing service.

## 1. Prerequisites

- Java 17 JDK
- Apache Maven 3.8 or later
- Bash (Linux or WSL) and OpenSSL

From the repository root, generate local demonstration keys and compile all modules:

```bash
java -version
mvn -version
bash scripts/generate-demo-keys.sh
mvn clean install
```

The root Maven project builds the Protocol Buffers contract and all three Java applications.

## 2. Local configuration

The last delivery requires the configured organization registry and matching local demonstration signing keys. The original key files were removed from the portfolio history. The provisioning script generates matching local RSA key pairs, which are excluded from Git. Never reuse these demonstration keys elsewhere.

The root POM's historical default organization is from an earlier delivery. For the final stage, explicitly set the node organization to one defined in the registry (such as OrgA).

## 3. Start the components

Open separate terminals from the project root. Start the sequencer first, then the node, then the client. The module-specific working directories matter because the sequencer and node read resources relative to their own module directories.

**Sequencer**

```bash
cd sequencer
mvn exec:java -Dexec.args="3001 4 5"
```

The arguments specify the port, maximum transactions per block and block time in seconds.

**Node**

```bash
cd node
mvn exec:java -Dexec.args="2001 OrgA localhost:3001"
```

The arguments specify the node's port, organization and sequencer address.

**Client**

```bash
cd client
mvn exec:java -Dexec.args="localhost:2001:OrgA"
```

The client accepts wallet and ledger commands at its interactive prompt. Use the official assignment for the complete syntax and the test inputs for example workflows.

## 4. Regression suite

The original runner is located at `tests/run_tests.sh`. It launches a new client for every numbered input file and compares stdout against the corresponding expected output. It does not start or reset the nodes or sequencer.

Review the client configuration in the Maven POM and the test assumptions before executing the suite. Some scenarios originate from earlier delivery stages and may require adjustment for the final organization and signature restrictions.

From the project root, after starting the services:

```bash
bash tests/run_tests.sh
```

The runner writes generated results into `tests/test-outputs/`, replacing results from earlier runs. Use a fresh local system state when repeating the suite.

For a fresh local build and regression run, use `bash scripts/verify-local.sh` from the repository root with ports 2001 and 3001 free. The script starts and stops its own local services and reports the observed test results. The full build and all 20 regression scenarios passed on 23 December 2026.

## 5. Further reading

- [Technical report](REPORT.md)
- [Original test guide](tests/README.md)
- [Official assignment](https://github.com/tecnico-distsys/BlockchainIST-2026/blob/master/blockchainIST.md)

