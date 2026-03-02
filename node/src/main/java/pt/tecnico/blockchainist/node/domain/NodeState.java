package pt.tecnico.blockchainist.node.domain;

import java.util.HashMap;

public class NodeState {
    
    // TODO Declare state maintained by each node
    // - The transaction ledger (up to A.2, a chain of individual transactions; after B.1, a chain of blocks)

    private HashMap<String, Wallet> wallets;

    public NodeState() {
        this.wallets = new HashMap<>();
        createWallet("banco","bc", 1000L);
    }

    public void createWallet(String userId, String walletId) {
        if (wallets.containsKey(walletId)) {
            throw new IllegalArgumentException("Wallet with ID '" + walletId + "' already exists");
        }
        wallets.put(walletId, new Wallet(userId, walletId));
    }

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
        wallets.remove(walletId);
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
    }

    public long readBalance(String walletId) {
        Wallet wallet = wallets.get(walletId);
        if (wallet == null) {
            throw new IllegalArgumentException("Wallet '" + walletId + "' not found");
        }
        return wallet.getBalance();
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("NodeState {");
        builder.append("Wallets: [");
        for (Wallet wallet : wallets.values()) {
            builder.append("{UserId: " + wallet.getUserId() + ", WalletId: " + wallet.getWalletId() + ", Balance: " + wallet.getBalance() + "},");
        }
        builder.append("]");
        builder.append("}");
        return builder.toString();
    }

    // TODO Add other operations (e.g., getBlockchainState)

}
