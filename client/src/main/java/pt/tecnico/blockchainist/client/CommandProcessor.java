package pt.tecnico.blockchainist.client;

import java.util.ArrayList;
import java.util.Scanner;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

import pt.tecnico.blockchainist.client.service.ClientNodeService;
import pt.tecnico.blockchainist.contract.CreateWalletResponse;
import pt.tecnico.blockchainist.contract.DeleteWalletResponse;
import pt.tecnico.blockchainist.contract.ReadBalanceResponse;
import pt.tecnico.blockchainist.contract.TransferResponse;
import pt.tecnico.blockchainist.contract.GetBlockchainStateResponse;
import pt.tecnico.blockchainist.contract.Transaction;
import io.grpc.StatusRuntimeException;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;

public class CommandProcessor {

    private static final String SPACE = " ";
    private static final String CREATE_BLOCKING = "C";
    private static final String CREATE_ASYNC = "c";
    private static final String DELETE_BLOCKING = "E";
    private static final String DELETE_ASYNC = "e";
    private static final String BALANCE_BLOCKING = "S";
    private static final String BALANCE_ASYNC = "s";
    private static final String TRANSFER_BLOCKING = "T";
    private static final String TRANSFER_ASYNC = "t";
    private static final String DEBUG_BLOCKCHAIN_STATE = "B";
    private static final String PAUSE = "P";
    private static final String EXIT = "X";

    private static final Pattern ID_PATTERN = Pattern.compile("^[a-zA-Z0-9]+$");

    private final AtomicLong commandCounter = new AtomicLong(0);
    private final ArrayList<ClientNodeService> nodes;
    private final boolean debug;

    public CommandProcessor(ArrayList<ClientNodeService> nodes, boolean debug) {
        this.nodes = nodes;
        this.debug = debug;
    }

    void userInputLoop() {

        Scanner scanner = new Scanner(System.in);
        boolean exit = false;

        while (!exit) {
            System.out.print("\n> ");
            String line = scanner.nextLine().trim();
            String[] split = line.split(SPACE);
            try {
                switch (split[0]) {
                    case CREATE_BLOCKING:
                        this.create(split, true);
                        break;

                    case CREATE_ASYNC:
                        this.create(split, false);
                        break;

                    case DELETE_BLOCKING:
                        this.delete(split, true);
                        break;

                    case DELETE_ASYNC:
                        this.delete(split, false);
                        break;

                    case BALANCE_BLOCKING:
                        this.balance(split, true);
                        break;

                    case BALANCE_ASYNC:
                        this.balance(split, false);
                        break;

                    case TRANSFER_BLOCKING:
                        this.transfer(split, true);
                        break;

                    case TRANSFER_ASYNC:
                        this.transfer(split, false);
                        break;

                    case DEBUG_BLOCKCHAIN_STATE:
                        this.debugBlockchainState(split);
                        break;

                    case PAUSE:
                        this.pause(split);
                        break;

                    case EXIT:
                        exit = true;
                        if (debug) {
                            System.err.println("[DEBUG] Shutting down client...");
                        }
                        // Shutdown all nodes
                        for (ClientNodeService node : nodes) {
                            node.shutdown();
                        }
                        if (debug) {
                            System.err.println("[DEBUG] Client shutdown complete");
                        }
                        break;

                    default:
                        printUsage();
                        break;
                }
            } catch (IllegalArgumentException e) {
                System.err.println("Error: " + e.getMessage());
                printUsage();
            }
        }
        scanner.close();
    }

    private void create(String[] split, boolean isBlocking) {
        this.checkCreateCommandArgs(split);

        Long commandNumber = this.commandCounter.incrementAndGet();

        String userId = split[1];
        String walletId = split[2];
        Integer nodeIndex = Integer.parseInt(split[3]);
        Integer nodeDelay = Integer.parseInt(split[4]);

        if (debug) {
            System.err.println("[DEBUG] Sending createWallet request for user: " + userId + ", wallet: " + walletId);
        }
        
        if (isBlocking) {
            int currentNode = nodeIndex;
            for (int attempt = 0; attempt < this.nodes.size(); attempt++) {
                ClientNodeService nodeService = this.nodes.get(currentNode);
                try {
                    CreateWalletResponse response = nodeService.createWallet(userId, walletId, nodeDelay);
                    System.out.println("OK " + commandNumber + response);
                    return;
                } catch (StatusRuntimeException e) {
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        currentNode = (currentNode + 1) % this.nodes.size();
                    } else {
                        System.err.println(status.getDescription());
                        return;
                    }
                }
            }
            System.err.println("[DEBUG] All nodes failed or are unavailable.");
        } else {
            createAsyncRetry(userId, walletId, nodeDelay, nodeIndex, commandNumber, 0);
        }
    }

    private void createAsyncRetry(String userId, String walletId, Integer nodeDelay, int currentNode, Long commandNumber, int attempt) {
        if (attempt >= this.nodes.size()) {
            System.err.println("[DEBUG] All nodes failed or are unavailable.");
            return;
        }

        ClientNodeService nodeService = this.nodes.get(currentNode);
        nodeService.createWalletNonBlocking(userId, walletId, nodeDelay, new StreamObserver<CreateWalletResponse>() { 
            
            @Override
            public void onNext(CreateWalletResponse response) {
                System.out.println("\nOK " + commandNumber + response);
            }

            @Override
            public void onError(Throwable t) {
                if (t instanceof StatusRuntimeException) {
                    StatusRuntimeException e = (StatusRuntimeException) t;
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        int nextNode = (currentNode + 1) % nodes.size();
                        createAsyncRetry(userId, walletId, nodeDelay, nextNode, commandNumber, attempt + 1);
                    } else {
                        System.err.println(status.getDescription());
                    }
                }
                else {
                    System.err.println(t.getMessage());
                }
            }

            @Override
            public void onCompleted() {
            }
        });
    }

    private void delete(String[] split, boolean isBlocking) {
        this.checkDeleteCommandArgs(split);

        Long commandNumber = this.commandCounter.incrementAndGet();

        String userId = split[1];
        String walletId = split[2];
        Integer nodeIndex = Integer.parseInt(split[3]);
        Integer nodeDelay = Integer.parseInt(split[4]);

        if (debug) {
            System.err.println("[DEBUG] Sending deleteWallet request for user: " + userId + ", wallet: " + walletId);
        }

        if (isBlocking) {
            int currentNode = nodeIndex;
            for (int attempt = 0; attempt < this.nodes.size(); attempt++) {
                ClientNodeService nodeService = this.nodes.get(currentNode);
                try {
                    DeleteWalletResponse response = nodeService.deleteWallet(userId, walletId, nodeDelay);
                    System.out.println("OK " + commandNumber + response);
                    return;
                } catch (StatusRuntimeException e) {
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        currentNode = (currentNode + 1) % this.nodes.size();
                    } else {
                        System.err.println(status.getDescription());
                        return;
                    }
                }
            }
            if (debug) {
            System.err.println("[DEBUG] All nodes failed or are unavailable.");
            }
        } else {
            deleteAsyncRetry(userId, walletId, nodeDelay, nodeIndex, commandNumber, 0);
        }
    }

    private void deleteAsyncRetry(String userId, String walletId, Integer nodeDelay, int currentNode, Long commandNumber, int attempt) {
        if (attempt >= this.nodes.size()) {
            if (debug) {
                System.err.println("[DEBUG] All nodes failed or are unavailable.");
            }
            return;
        }

        ClientNodeService nodeService = this.nodes.get(currentNode);
        nodeService.deleteWalletNonBlocking(userId, walletId, nodeDelay, new StreamObserver<DeleteWalletResponse>() {
            
            @Override
            public void onNext(DeleteWalletResponse response) {
                System.out.println("\nOK " + commandNumber + response);
            }

            @Override
            public void onError(Throwable t) {
                if (t instanceof StatusRuntimeException) {
                    StatusRuntimeException e = (StatusRuntimeException) t;
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        int nextNode = (currentNode + 1) % nodes.size();
                        deleteAsyncRetry(userId, walletId, nodeDelay, nextNode, commandNumber, attempt + 1);
                    } else {
                        System.err.println(status.getDescription());
                    }
                }
                else {
                    System.err.println(t.getMessage());
                }
            }

            @Override
            public void onCompleted() {
            }
        });
    }

    private void balance(String[] split, boolean isBlocking) {
        this.checkBalanceCommandArgs(split);

        Long commandNumber = this.commandCounter.incrementAndGet();

        String walletId = split[1];
        Integer nodeIndex = Integer.parseInt(split[2]);
        Integer nodeDelay = Integer.parseInt(split[3]);

        if (debug) {
            System.err.println("[DEBUG] Sending readBalance request for wallet: " + walletId);
        }
        
        if (isBlocking) {
            int currentNode = nodeIndex;
            for (int attempt = 0; attempt < this.nodes.size(); attempt++) {
                ClientNodeService nodeService = this.nodes.get(currentNode);
                try {
                    ReadBalanceResponse response = nodeService.readBalance(walletId, nodeDelay);
                    System.out.println("OK " + commandNumber + "\n" + response.getBalance());
                    return;
                } catch (StatusRuntimeException e) {
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        currentNode = (currentNode + 1) % this.nodes.size();
                    } else {
                        System.err.println(status.getDescription());
                        return;
                    }
                }
            }
            if (debug) {
                System.err.println("[DEBUG] All nodes failed or are unavailable.");
            }
        } else {
            balanceAsyncRetry(walletId, nodeDelay, nodeIndex, commandNumber, 0);
        }
    }

    private void balanceAsyncRetry(String walletId, Integer nodeDelay, int currentNode, Long commandNumber, int attempt) {
        if (attempt >= this.nodes.size()) {
            if (debug) {
                System.err.println("[DEBUG] All nodes failed or are unavailable.");
            }
            return;
        }

        ClientNodeService nodeService = this.nodes.get(currentNode);
        nodeService.readBalanceNonBlocking(walletId, nodeDelay, new StreamObserver<ReadBalanceResponse>() {
            
            @Override
            public void onNext(ReadBalanceResponse response) {
                System.out.println("\nOK " + commandNumber + "\n" + response.getBalance());
            }

            @Override
            public void onError(Throwable t) {
                if (t instanceof StatusRuntimeException) {
                    StatusRuntimeException e = (StatusRuntimeException) t;
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        int nextNode = (currentNode + 1) % nodes.size();
                        balanceAsyncRetry(walletId, nodeDelay, nextNode, commandNumber, attempt + 1);
                    } else {
                        System.err.println(status.getDescription());
                    }
                }
                else {
                    System.err.println(t.getMessage());
                }
            }

            @Override
            public void onCompleted() {
            }
        });
    }

    private void transfer(String[] split, boolean isBlocking) {
        this.checkTransferCommandArgs(split);

        Long commandNumber = this.commandCounter.incrementAndGet();

        String sourceUserId = split[1];
        String sourceWalletId = split[2];
        String destinationWalletId = split[3];
        Long amount = Long.parseLong(split[4]);
        Integer nodeIndex = Integer.parseInt(split[5]);
        Integer nodeDelay = Integer.parseInt(split[6]);

        if (debug) {
            System.err.println("[DEBUG] Sending transfer request from " + sourceWalletId + " to " + destinationWalletId + ", amount: " + amount);
        }

        if (isBlocking) {
            int currentNode = nodeIndex;
            for (int attempt = 0; attempt < this.nodes.size(); attempt++) {
                ClientNodeService nodeService = this.nodes.get(currentNode);
                try {
                    TransferResponse response = nodeService.transfer(sourceUserId, sourceWalletId, destinationWalletId, amount, nodeDelay);
                    System.out.println("OK " + commandNumber + response);
                    return;
                } catch (StatusRuntimeException e) {
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        currentNode = (currentNode + 1) % this.nodes.size();
                    } else {
                        System.err.println(status.getDescription());
                        return;
                    }
                }
            }
            if (debug) {
                System.err.println("[DEBUG] All nodes failed or are unavailable.");
            }
        } else {
            transferAsyncRetry(sourceUserId, sourceWalletId, destinationWalletId, amount, nodeDelay, nodeIndex, commandNumber, 0);
        }
    }

    private void transferAsyncRetry(String sourceUserId, String sourceWalletId, String destinationWalletId, Long amount, Integer nodeDelay, int currentNode, Long commandNumber, int attempt) {
        if (attempt >= this.nodes.size()) {
            if (debug) {
                System.err.println("[DEBUG] All nodes failed or are unavailable.");
            }
            return;
        }

        ClientNodeService nodeService = this.nodes.get(currentNode);
        nodeService.transferNonBlocking(sourceUserId, sourceWalletId, destinationWalletId, amount, nodeDelay, new StreamObserver<TransferResponse>() {
            @Override
            public void onNext(TransferResponse response) {
                System.out.println("\nOK " + commandNumber + response);
            }

            @Override
            public void onError(Throwable t) {
                if (t instanceof StatusRuntimeException) {
                    StatusRuntimeException e = (StatusRuntimeException) t;
                    Status status = e.getStatus();
                    if (status.getCode() == Status.Code.UNAVAILABLE || status.getCode() == Status.Code.DEADLINE_EXCEEDED) {
                        if (debug) {
                            System.err.println("[DEBUG] Node " + currentNode + " failed or did not respond. Trying the next...");
                        }
                        int nextNode = (currentNode + 1) % nodes.size();
                        transferAsyncRetry(sourceUserId, sourceWalletId, destinationWalletId, amount, nodeDelay, nextNode, commandNumber, attempt + 1);
                    } else {
                        System.err.println(status.getDescription());
                    }
                }
                else {
                    System.err.println(t.getMessage());
                }
            }

            @Override
            public void onCompleted() {
            }
        });
    }

    private void debugBlockchainState(String[] split) {
        this.checkDebugBlockchainStateArgs(split);

        Long commandNumber = this.commandCounter.incrementAndGet();

        Integer nodeIndex = Integer.parseInt(split[1]);

        ClientNodeService nodeService = this.nodes.get(nodeIndex);

        try {
            GetBlockchainStateResponse response = nodeService.getBlockchainState();
            System.out.println("OK " + commandNumber);
            int i = 1;
            for (Transaction tx : response.getTransactionsList()) {
                System.out.println(i + ". " + formatTransaction(tx));
                i++;
            }
        } catch (StatusRuntimeException e) {
            Status status = e.getStatus();
            System.err.println(status.getDescription());
        }
    }

    private String formatTransaction(Transaction tx) {
        if (tx.hasCreateWallet()) {
            return String.format("CREATE_WALLET: %s -> %s",
                tx.getCreateWallet().getUserId(),
                tx.getCreateWallet().getWalletId());
        } else if (tx.hasDeleteWallet()) {
            return String.format("DELETE_WALLET: %s -> %s",
                tx.getDeleteWallet().getUserId(),
                tx.getDeleteWallet().getWalletId());
        } else if (tx.hasTransfer()) {
            return String.format("TRANSFER: %s -> %s (%d) [user: %s]",
                tx.getTransfer().getSrcWalletId(),
                tx.getTransfer().getDstWalletId(),
                tx.getTransfer().getValue(),
                tx.getTransfer().getSrcUserId());
        } else {
            return "UNKNOWN_TRANSACTION";
        }
    }

    private void pause(String[] split) {
        this.checkPauseArgs(split);

        Integer time;

        time = Integer.parseInt(split[1]);

        try {
            Thread.sleep(time * 1000);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    private void checkCreateCommandArgs(String[] split) {
        // C|c <user_id> <wallet_id> <node_index> <node_delay>
        if (split.length != 5) {
            throw new IllegalArgumentException("Expected 5 arguments, got " + split.length);
        }

        if (!ID_PATTERN.matcher(split[1]).matches()) {
            throw new IllegalArgumentException("Expected User ID to be composed of ASCII alphanumeric characters, got \"" + split[1] + "\"");
        }

        if (!ID_PATTERN.matcher(split[2]).matches()) {
            throw new IllegalArgumentException("Expected Wallet ID to be composed of ASCII alphanumeric characters, got \"" + split[2] + "\"");
        }

        try {
            int nodeIndex = Integer.parseInt(split[3]);
            if (nodeIndex < 0 || nodeIndex >= this.nodes.size()) {
                throw new IllegalArgumentException("Node index must be between 0 and " + (this.nodes.size() - 1));
            }
            if (Integer.parseInt(split[4]) < 0) {
                throw new IllegalArgumentException("Node delay cannot be negative");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected initial balance, node number, and node delay to be integers");
        }
    }

    private void checkDeleteCommandArgs(String[] split) {
        // E|e <user_id> <wallet_id> <node_index> <node_delay>
        if (split.length != 5) {
            throw new IllegalArgumentException("Expected 5 arguments, got " + split.length);
        }

        if (!ID_PATTERN.matcher(split[1]).matches()) {
            throw new IllegalArgumentException("Expected User ID to be composed of ASCII alphanumeric characters, got \"" + split[1] + "\"");
        }

        if (!ID_PATTERN.matcher(split[2]).matches()) {
            throw new IllegalArgumentException("Expected Wallet ID to be composed of ASCII alphanumeric characters, got \"" + split[2] + "\"");
        }

        try {
            int nodeIndex = Integer.parseInt(split[3]);
            if (nodeIndex < 0 || nodeIndex >= this.nodes.size()) {
                throw new IllegalArgumentException("Node index must be between 0 and " + (this.nodes.size() - 1));
            }
            if (Integer.parseInt(split[4]) < 0) {
                throw new IllegalArgumentException("Node delay cannot be negative");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected node number and node delay to be integers");
        }
    }

    private void checkBalanceCommandArgs(String[] split) {
        // S|s <wallet_id> <node_index> <node_delay>
        if (split.length != 4) {
            throw new IllegalArgumentException("Expected 4 arguments, got " + split.length);
        }

        if (!ID_PATTERN.matcher(split[1]).matches()) {
            throw new IllegalArgumentException("Expected Wallet ID to be composed of ASCII alphanumeric characters, got \"" + split[1] + "\"");
        }

        try {
            int nodeIndex = Integer.parseInt(split[2]);
            if (nodeIndex < 0 || nodeIndex >= this.nodes.size()) {
                throw new IllegalArgumentException("Node index must be between 0 and " + (this.nodes.size() - 1));
            }
            if (Integer.parseInt(split[3]) < 0) {
                throw new IllegalArgumentException("Node delay cannot be negative");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected node number and node delay to be integers");
        }
    }

    private void checkTransferCommandArgs(String[] split) {
        // T|t <source_user_id> <source_wallet_id> <destination_wallet_id> <amount> <node_index> <node_delay>
        if (split.length != 7) {
            throw new IllegalArgumentException("Expected 7 arguments, got " + split.length);
        }

        if (!ID_PATTERN.matcher(split[1]).matches()) {
            throw new IllegalArgumentException("Expected Source User ID to be composed of ASCII alphanumeric characters, got \"" + split[1] + "\"");
        }

        if (!ID_PATTERN.matcher(split[2]).matches()) {
            throw new IllegalArgumentException("Expected Source Wallet ID to be composed of ASCII alphanumeric characters, got \"" + split[2] + "\"");
        }

        if (!ID_PATTERN.matcher(split[3]).matches()) {
            throw new IllegalArgumentException("Expected Destination Wallet ID to be composed of ASCII alphanumeric characters, got \"" + split[1] + "\"");
        }

        try {
            if (Long.parseLong(split[4]) < 0) {
                throw new IllegalArgumentException("Amount cannot be negative");
            }
            int nodeIndex = Integer.parseInt(split[5]);
            if (nodeIndex < 0 || nodeIndex >= this.nodes.size()) {
                throw new IllegalArgumentException("Node index must be between 0 and " + (this.nodes.size() - 1));
            }
            if (Integer.parseInt(split[6]) < 0) {
                throw new IllegalArgumentException("Node delay cannot be negative");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected amount, node number, and node delay to be integers");
        }
    }

    private void checkDebugBlockchainStateArgs(String[] split) {
        // B <node_index>
        if (split.length != 2) {
            throw new IllegalArgumentException("Expected 2 arguments, got " + split.length);
        }

        try {
            int nodeIndex = Integer.parseInt(split[1]);
            if (nodeIndex < 0 || nodeIndex >= this.nodes.size()) {
                throw new IllegalArgumentException("Node index must be between 0 and " + (this.nodes.size() - 1));
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected node index to be an integer");
        }
    }

    private void checkPauseArgs(String[] split) {
        // P <integer>
        if (split.length != 2) {
            throw new IllegalArgumentException("Expected 2 arguments, got " + split.length);
        }

        try {
            if (Integer.parseInt(split[1]) < 0) {
                throw new IllegalArgumentException("Pause time cannot be negative");
            }
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected pause time to be an integer");
        }
    }

    private static void printUsage() {
        System.err.println("Usage:\n" +
                "- C|c <user_id> <wallet_id> <node_index> <node_delay>\n" +
                "- E|e <user_id> <wallet_id> <node_index> <node_delay>\n" +
                "- S|s <wallet_id> <node_index> <node_delay>\n" +
                "- T|t <source_user_id> <source_wallet_id> <destination_wallet_id> <amount> <node_index> <node_delay>\n" +
                "- B <node_index>\n" +
                "- P <integer>\n" +
                "- X\n");
    }
}