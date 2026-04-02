package pt.tecnico.blockchainist.node.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import pt.tecnico.blockchainist.contract.Transaction;
import pt.tecnico.blockchainist.contract.Block;
import pt.tecnico.blockchainist.contract.CreateWalletRequest;
import pt.tecnico.blockchainist.contract.DeleteWalletRequest;
import pt.tecnico.blockchainist.contract.TransferRequest;

public class NodeState {

    private HashMap<String, Wallet> wallets;
    //REVER NECESSIDADE DESTE TRANSACTIONS
    private List<Transaction> transactions;
    private HashMap<Integer, Transaction> pendingTransactions;
    private HashMap<Integer, Exception> transactionErrors; // Track failed transactions
    private int nextTransactionToExecute;
    private boolean debug;

    private HashMap<Integer, Block> pendingBlocks;
    private List<Block> blockchain;
    private int nextBlockToExecute;

    private ConcurrentHashMap<Integer, Object> threadsWaitingForTransactions;

    public NodeState(boolean debug) {
        this.wallets = new HashMap<>();
        this.transactions = new ArrayList<>();
        this.pendingTransactions = new HashMap<>();
        this.transactionErrors = new HashMap<>();
        this.nextTransactionToExecute = 1;
        this.nextBlockToExecute = 1;
        this.debug = debug;

        this.pendingBlocks = new HashMap<>();
        this.blockchain = new ArrayList<>();

        threadsWaitingForTransactions = new ConcurrentHashMap<>();

        createWalletInternal("BC","bc", 1000L);
    }

    public int getNextBlockToExecute() {
        return nextBlockToExecute;
    }

    public Transaction createCreateWalletTransaction(CreateWalletRequest request) {
        Transaction transaction = Transaction.newBuilder()
            .setCreateWallet(request)
            .build();
        return transaction;
    }

    public Transaction createDeleteWalletTransaction(DeleteWalletRequest request) {
        Transaction transaction = Transaction.newBuilder()
            .setDeleteWallet(request)
            .build();
        return transaction;
    }

    public Transaction createTransferTransaction(TransferRequest request) {
        Transaction transaction = Transaction.newBuilder()
            .setTransfer(request)
            .build();
        return transaction;
    }

    public synchronized void addPendingTransaction(Integer sequenceNumber, Transaction transaction) {
        pendingTransactions.put(sequenceNumber, transaction);
        if (debug) {
            System.err.println("[DEBUG] Added transaction with sequence number " + sequenceNumber + " to pending list");
        }
    }

    public synchronized void addPendingBlock(Integer blockSequenceNumber, Block block) {
        pendingBlocks.put(blockSequenceNumber, block);
        if (debug) {
            System.err.println("[DEBUG] Added block with sequence number " + blockSequenceNumber + " to pending list");
        }
    }

    public synchronized void executePendingBlocks() {
        while (pendingBlocks.containsKey(nextBlockToExecute)) {
            Block block = pendingBlocks.remove(nextBlockToExecute);
            if (debug) {
                System.err.println("[DEBUG] Executing block with sequence number " + nextBlockToExecute);
            }
            
            executeBlock(block);
            blockchain.add(block);
            
            nextBlockToExecute++;
            //notifyAll(); // Notify waiting threads
        }
    }

    //acho que ja nao e preciso
    public synchronized void oldWaitForTransactionExecution(Integer transactionSequenceNumber) throws Exception {
        while (nextTransactionToExecute <= transactionSequenceNumber) {
            wait();
        }
        // After execution, check if the transaction failed
        if (transactionErrors.containsKey(transactionSequenceNumber)) {
            Exception error = transactionErrors.remove(transactionSequenceNumber);
            throw error; // Re-throw the exception to the waiting client
        }
    }

    // exchange transaction with the server and wait for its execution
    public void waitForTransactionExecution(Integer transactionSequenceNumber) throws Exception {

        Object token = new Object();
        synchronized (token) {
            threadsWaitingForTransactions.put(transactionSequenceNumber, token);
            token.wait();
        }

        if (transactionErrors.containsKey(transactionSequenceNumber)) {
            Exception error = transactionErrors.remove(transactionSequenceNumber);
            throw error; // Re-throw the exception to the waiting client
        }
    }

    private void executeTransaction(Transaction transaction) {
        if (transaction.hasCreateWallet()) {
            CreateWalletRequest request = transaction.getCreateWallet();
            createWalletInternal(request.getUserId(), request.getWalletId());
        } else if (transaction.hasDeleteWallet()) {
            DeleteWalletRequest request = transaction.getDeleteWallet();
            deleteWalletInternal(request.getUserId(), request.getWalletId());
        } else if (transaction.hasTransfer()) {
            TransferRequest request = transaction.getTransfer();
            transferInternal(request.getSrcUserId(), request.getSrcWalletId(), 
                           request.getDstWalletId(), request.getValue());
        }
    }

    private void executeBlock(Block block) {

        for (Transaction transaction : block.getTransactionsList()) {
            try {
                executeTransaction(transaction);
                transactions.add(transaction);

                Object token = threadsWaitingForTransactions.remove(nextTransactionToExecute);
                if (token != null) {
                    synchronized(token) {
                        token.notify();
                    }
                }

                if (debug) {
                    System.err.println("[DEBUG] Applied operation to state: transaction " + nextTransactionToExecute + " executed successfully");
                }
                
            } catch (Exception e) {
                if (debug) {
                    System.err.println("[DEBUG] Transaction " + nextTransactionToExecute + " failed: " + e.getMessage());
                }
                transactionErrors.put(nextTransactionToExecute, e);

                Object token = threadsWaitingForTransactions.remove(nextTransactionToExecute);
                if (token != null) {
                    synchronized (token) {
                        token.notify();
                    }
                }
            }
            nextTransactionToExecute++;
        }
    }

    public void createWalletInternal(String userId, String walletId) {
        if (wallets.containsKey(walletId)) {
            throw new IllegalArgumentException("Wallet with ID '" + walletId + "' already exists");
        }
        wallets.put(walletId, new Wallet(userId, walletId));
    }

    public void createWalletInternal(String userId, String walletId, Long initialBalance) {
        Wallet wallet = new Wallet(userId, walletId);
        wallet.setBalance(initialBalance);
        wallets.put(walletId, wallet);
    }

    private void deleteWalletInternal(String userId, String walletId) {
        Wallet wallet = wallets.get(walletId);
        if (wallet == null) {
            throw new IllegalArgumentException("Wallet '" + walletId + "' not found");
        }
        if (!wallet.getUserId().equals(userId)) {
            throw new IllegalStateException("User '" + userId + "' does not own wallet '" + walletId + "'");
        }
        if (wallet.getBalance() != 0) {
            throw new IllegalStateException("Cannot delete wallet '" + walletId + "' with non-zero balance: " + wallet.getBalance());
        }
        wallets.remove(walletId);
    }

    private void transferInternal(String srcUserId, String srcWalletId, String dstWalletId, Long amount) {
        Wallet srcWallet = wallets.get(srcWalletId);
        Wallet dstWallet = wallets.get(dstWalletId);
        
        if (srcWallet == null) {
            throw new IllegalArgumentException("Source wallet '" + srcWalletId + "' not found");
        }
        if (dstWallet == null) {
            throw new IllegalArgumentException("Destination wallet '" + dstWalletId + "' not found");
        }
        if (!srcWallet.getUserId().equals(srcUserId)) {
            throw new IllegalStateException("User '" + srcUserId + "' does not own source wallet '" + srcWalletId + "'");
        }
        if (srcWallet.getBalance() < amount) {
            throw new IllegalStateException("Insufficient balance in wallet '" + srcWalletId + "': has " + srcWallet.getBalance() + ", needs " + amount);
        }
        
        srcWallet.setBalance(srcWallet.getBalance() - amount);
        dstWallet.setBalance(dstWallet.getBalance() + amount);
    }

    public long readBalance(String walletId) {
        Wallet wallet = wallets.get(walletId);
        if (wallet == null) {
            throw new IllegalArgumentException("Wallet '" + walletId + "' not found");
        }
        return wallet.getBalance();
    }

    public List<Transaction> getBlockchainState() {
        // Return a copy to prevent external modification
        return new ArrayList<>(transactions);
    }

    @Override
    public String toString() {
        // String representation for debugging purposes
        StringBuilder builder = new StringBuilder();
        builder.append("NodeState {");
        builder.append("Wallets: [");
        for (Wallet wallet : wallets.values()) {
            builder.append("{UserId: " + wallet.getUserId() + ", WalletId: " + wallet.getWalletId() + ", Balance: " + wallet.getBalance() + "}");
        }
        builder.append("] ");
        builder.append("Transactions: " + transactions.size());
        builder.append("}");
        return builder.toString();
    }

}
