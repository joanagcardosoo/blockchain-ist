package pt.tecnico.blockchainist.node.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import pt.tecnico.blockchainist.contract.Transaction;
import pt.tecnico.blockchainist.contract.Block;
import pt.tecnico.blockchainist.contract.CreateWalletRequest;
import pt.tecnico.blockchainist.contract.DeleteWalletRequest;
import pt.tecnico.blockchainist.contract.TransferRequest;

public class NodeState {

    private HashMap<String, Wallet> wallets;
    //REVER NECESSIDADE DESTE TRANSACTIONS
    private List<Transaction> transactions;
    //NAO ESTA A SER USADO
    private HashMap<Integer, Transaction> pendingTransactions;
    private HashMap<Integer, Exception> transactionErrors; // Track failed transactions
    private int nextTransactionToExecute;
    private boolean debug;

    private HashMap<Integer, Block> pendingBlocks;
    private List<Block> blockchain;
    private int nextBlockToExecute;

    private ConcurrentHashMap<Integer, Object> threadsWaitingForTransactions;
    private final ReentrantReadWriteLock stateLock;

    private Map<String, Integer> walletsToBeModified;
    public record PendingTransfer(Transaction transfer, Object lock) {};
    private BlockingQueue<PendingTransfer> transfersToBeApplied;
    private Set<String> locallyExecutedTransfers;

    public NodeState(boolean debug) {
        this.wallets = new HashMap<>();
        this.transactions = new ArrayList<>();
        this.pendingTransactions = new HashMap<>();
        this.transactionErrors = new HashMap<>();
        this.nextTransactionToExecute = 1;
        this.nextBlockToExecute = 1;
        this.debug = debug;
        this.stateLock = new ReentrantReadWriteLock(true);

        this.pendingBlocks = new HashMap<>();
        this.blockchain = new ArrayList<>();

        threadsWaitingForTransactions = new ConcurrentHashMap<>();
        walletsToBeModified = new HashMap<>();
        transfersToBeApplied = new LinkedBlockingQueue<>();
        locallyExecutedTransfers = new HashSet<>();

        createWalletInternal("BC","bc", 1000L);
    }

    public Wallet getWalletById(String walletId) {
        stateLock.readLock().lock();
        try {
            return wallets.get(walletId);
        } finally {
            stateLock.readLock().unlock();
        }
    }

    public boolean walletExists(String walletId) {
        stateLock.readLock().lock();
        try {
            return wallets.get(walletId) != null;
        } finally {
            stateLock.readLock().unlock();
        }
    }

    public boolean walletMayBeDeleted(String walletId) {
        stateLock.readLock().lock();
        try {
            return wallets.get(walletId).walletMayBeDeleted();
        } finally {
            stateLock.readLock().unlock();
        }
    }

    public boolean walletOwnedByUser(String walletId, String userId) {
        stateLock.readLock().lock();
        try {
            Wallet wallet = wallets.get(walletId);
            return wallet != null && wallet.getUserId().equals(userId);
        } finally {
            stateLock.readLock().unlock();
        }
    }

    public boolean hasSufficientBalance(String walletId, Long amount) {
        stateLock.readLock().lock();
        try {
            Wallet wallet = wallets.get(walletId);
            return wallet != null && wallet.getBalance() >= amount;
        } finally {
            stateLock.readLock().unlock();
        }
    }

    public void markWalletMayBeDeleted(String walletId) {
        stateLock.writeLock().lock();
        try {
            Wallet wallet = wallets.get(walletId);
            if (wallet != null) {
                wallet.setMayBeDeleted();
            }
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    public int getNextBlockToExecute() {
        return nextBlockToExecute;
    }

    public void setWalletToBeModified(String walletId) {
        walletsToBeModified.merge(walletId, 1, Integer::sum);
    }

    public void removeWalletToBeModified(String walletId) {
        walletsToBeModified.merge(walletId, -1, Integer::sum);
        if (walletsToBeModified.get(walletId) == 0) {
            walletsToBeModified.remove(walletId);
        }
    }

    public boolean walletToBeModified(String walletId) {
        return walletsToBeModified.containsKey(walletId);
    }

    public synchronized boolean walletsCauseConcurrency(String srcWalletId, String dstWalletId) {
        return (walletToBeModified(srcWalletId) || walletToBeModified(dstWalletId));
    }

    public synchronized void registerWalletsToBeModified(String srcWalletId, String dstWalletId) {
        setWalletToBeModified(srcWalletId);
        setWalletToBeModified(dstWalletId); 
    }

    public synchronized void releaseWalletsToBeModified(String srcWalletId, String dstWalletId) {
        removeWalletToBeModified(srcWalletId);
        removeWalletToBeModified(dstWalletId);
    }

    public void addPendingTransferToBeApplied(Transaction transfer, Object lock) {
        PendingTransfer pendingTransfer = new PendingTransfer(transfer, lock);
        transfersToBeApplied.add(pendingTransfer);
    }

    public void removePendingTransferToBeApplied() {
        transfersToBeApplied.poll();
    }

    public PendingTransfer viewNextTransferToBeApplied() {
        return transfersToBeApplied.peek();
    }

    public boolean existsTransfersToBeApplied() {
        return this.transfersToBeApplied.isEmpty();
    }

    public synchronized void addLocallyExecutedTransfer(String transactionId) {
        this.locallyExecutedTransfers.add(transactionId);
    }

    public synchronized boolean transferWasLocallyExecuted(String transactionId) {
        return locallyExecutedTransfers.contains(transactionId);
    }

    public synchronized void removeLocallyExecutedTransfer(String transactionId) {
        this.locallyExecutedTransfers.remove(transactionId);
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

    // ESTE METODO NAO ESTA A SER USADO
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
        stateLock.writeLock().lock();
        try {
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
        } finally {
            stateLock.writeLock().unlock();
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

        stateLock.writeLock().lock();
        try {
            if (transactionErrors.containsKey(transactionSequenceNumber)) {
                Exception error = transactionErrors.remove(transactionSequenceNumber);
                throw error; // Re-throw the exception to the waiting client
            }
        } finally {
            stateLock.writeLock().unlock();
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
            String transactionId = request.getTransactionId();
            if (transferWasLocallyExecuted(transactionId)) {
                removeLocallyExecutedTransfer(transactionId);
            }
            else {
                transferInternal(request.getSrcUserId(), request.getSrcWalletId(), 
                                request.getDstWalletId(), request.getValue());
            }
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
        stateLock.writeLock().lock();
        try {
            if (wallets.containsKey(walletId)) {
                throw new IllegalArgumentException("Wallet with ID '" + walletId + "' already exists");
            }
            wallets.put(walletId, new Wallet(userId, walletId));
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    public void createWalletInternal(String userId, String walletId, Long initialBalance) {
        stateLock.writeLock().lock();
        try {
            Wallet wallet = new Wallet(userId, walletId);
            wallet.setBalance(initialBalance);
            wallets.put(walletId, wallet);
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    private void deleteWalletInternal(String userId, String walletId) {
        stateLock.writeLock().lock();
        try {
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
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    private void transferInternal(String srcUserId, String srcWalletId, String dstWalletId, Long amount) {
        stateLock.writeLock().lock();
        try {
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
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    public void localTransfer(String srcWalletId, String dstWalletId, Long amount) {
        stateLock.writeLock().lock();
        try {
            Wallet srcWallet = wallets.get(srcWalletId);
            Wallet dstWallet = wallets.get(dstWalletId);
            srcWallet.setBalance(srcWallet.getBalance() - amount);
            dstWallet.setBalance(dstWallet.getBalance() + amount);
        } finally {
            stateLock.writeLock().unlock();
        }
    }

    public long readBalance(String walletId) {
        stateLock.readLock().lock();
        try {
            Wallet wallet = wallets.get(walletId);
            if (wallet == null) {
                throw new IllegalArgumentException("Wallet '" + walletId + "' not found");
            }
            return wallet.getBalance();
        } finally {
            stateLock.readLock().unlock();
        }
    }

    public List<Transaction> getBlockchainState() {
        stateLock.readLock().lock();
        try {
            // Return a copy to prevent external modification
            return new ArrayList<>(transactions);
        } finally {
            stateLock.readLock().unlock();
        }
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
