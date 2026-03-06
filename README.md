# BlockchainIST

Distributed Systems Project 2026

**Group A51**

**Difficulty level: I am Death incarnate!**

### Team Members

| Number | Name              | User                                 | Email                                       |
|--------|-------------------|--------------------------------------|---------------------------------------------|
| [student ID redacted] | Joana Cardoso     | <https://github.com/joanagcardosoo>  | <[email redacted]>     |
| [student ID redacted] | Chloé Romão       | <https://github.com/chloeromao>      | <[email redacted]>            |
| [student ID redacted] | João Carvalho     | <https://github.com/joaoccarvalhoo>  | <[email redacted]> |

## Getting Started

The overall system is made up of several modules.
The definition of messages and services is in _Contract_.

See the [Project Statement](https://github.com/tecnico-distsys/BlockchainIST-2026) for a complete domain and system description.

### Prerequisites

The Project is configured with Java 17 (which is only compatible with Maven >= 3.8), but if you want to use Java 11 you
can too -- just downgrade the version in the POMs.

To confirm that you have them installed and which versions they are, run in the terminal:

```s
javac -version
mvn -version
```

### Installation

To compile and install all modules:

```s
mvn clean install
```


## Testing

### Compilation

To compile the project, run on the root folder:

```s
mvn clean compile
```

### Running Tests

**Important:** Before running the tests, you must have both the sequencer and node services running.

#### 1. Start the Sequencer

In a terminal, navigate to the sequencer directory and run:

```s
cd sequencer
mvn exec:java
```

#### 2. Start the Node

In another terminal, navigate to the node directory and run:

```s
cd node
mvn exec:java
```

#### 3. Run the Test Suite

Once both services are running, execute the test script on the root folder:

```s
./tests/run_tests.sh
```

The test suite includes 20 tests that validate various edge cases and functionality of the blockchain implementation, including:
- Wallet creation and deletion
- Balance transfers
- Authorization checks
- Error handling for invalid operations

Test results will be displayed in the terminal, showing which tests passed or failed along with client error messages printed on stderr.

## Built With

* [Maven](https://maven.apache.org/) - Build and dependency management tool;
* [gRPC](https://grpc.io/) - RPC framework.