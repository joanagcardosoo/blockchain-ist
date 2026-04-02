package pt.tecnico.blockchainist.node.domain;

public class Wallet {
    
    private String userId;
    private String walletId;
    private long balance;
    private volatile boolean mayBeDeleted;

    public Wallet(String userId, String walletId) {
        this.walletId = walletId;
        this.userId = userId;
        this.balance = 0L;
        this.mayBeDeleted = false;
    }

    public String getWalletId() {
        return walletId;
    }

    public String getUserId() {
        return userId;
    }

    public long getBalance() {
        return balance;
    }

    public void setBalance(long balance) {
        this.balance = balance;
    }

    public boolean walletMayBeDeleted() {
        return this.mayBeDeleted;
    }

    public void setMayBeDeleted() {
        this.mayBeDeleted = true;
    }
}
