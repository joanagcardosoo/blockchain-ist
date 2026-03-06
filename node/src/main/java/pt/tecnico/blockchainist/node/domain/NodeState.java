package pt.tecnico.blockchainist.node.domain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import pt.tecnico.blockchainist.contract.Transaction;
import pt.tecnico.blockchainist.contract.CreateWalletRequest;
import pt.tecnico.blockchainist.contract.DeleteWalletRequest;
import pt.tecnico.blockchainist.contract.TransferRequest;

public class NodeState {

    private HashMap<String, Wallet> wallets;
    private List<Transaction> transactions;
    private HashMap<Integer, Transaction> pendingTransactions;

    public NodeState() {
        this.wallets = new HashMap<>();
        this.transactions = new ArrayList<>();
        createWallet("BC","bc", 1000L);
    }

    public void createWallet(String userId, String walletId) {
        if (wallets.containsKey(walletId)) {
            throw new IllegalArgumentException("Wallet with ID '" + walletId + "' already exists");
        }
        wallets.put(walletId, new Wallet(userId, walletId));
    }

    public Transaction createCreateWalletTransaction(CreateWalletRequest request) {

        Transaction transaction = Transaction.newBuilder()
            .setCreateWallet(request)
            .build();

        return transaction;
    }

    public void saveTransaction(Integer sequenceNumber, Transaction transaction) {
        transactions.add(transaction);
    }

    //public void createWallet(String userId, String walletId) {
    //    if (wallets.containsKey(walletId)) {
    //        throw new IllegalArgumentException("Wallet with ID '" + walletId + "' already exists");
    //    }
    //    wallets.put(walletId, new Wallet(userId, walletId));
    //    
    //    // Record transaction
    //    CreateWalletRequest request = CreateWalletRequest.newBuilder() // isto ja foi criado no cliente, iamos tar a criar duas vezes
    //        .setUserId(userId)
    //        .setWalletId(walletId)
    //        .build();
    //    Transaction transaction = Transaction.newBuilder()
    //        .setCreateWallet(request)
    //        .build();
    //    transactions.add(transaction);
    //}

    public void createWallet(String userId, String walletId, Long initialBalance) {
        Wallet wallet = new Wallet(userId, walletId);
        wallet.setBalance(initialBalance);
        wallets.put(walletId, wallet);
    }

    public void deleteWallet(String userId, String walletId) {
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
        
        // Record transaction
        DeleteWalletRequest request = DeleteWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .build();
        Transaction transaction = Transaction.newBuilder()
            .setDeleteWallet(request)
            .build();
        transactions.add(transaction);
    }

    public void transfer(String srcUserId, String srcWalletId, String dstWalletId, Long amount) {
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
        
        // Record transaction
        TransferRequest request = TransferRequest.newBuilder()
            .setSrcUserId(srcUserId)
            .setSrcWalletId(srcWalletId)
            .setDstWalletId(dstWalletId)
            .setValue(amount)
            .build();
        Transaction transaction = Transaction.newBuilder()
            .setTransfer(request)
            .build();
        transactions.add(transaction);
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
