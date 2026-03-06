public class BlockchainState {
    
    private List<Transaction> blockchain;
    private AtomicInteger sequenceNumber;

    public BlockchainState() {
        this.blockhain = new ArrayList<>();
        this.sequenceNumber = new AtomicInteger(0); // deveria ser um numero passado como argumento por causa de persistencia?????
    }

    public void addTransaction(Transaction transaction) {
        blockchain.add(transaction);
    }

    public AtomicInteger getSequenceNumber() {
        return this.sequenceNumber.incrementAndGet();
    }

}
