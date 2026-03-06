package pt.tecnico.blockchainist.sequencer.domain;

import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import pt.tecnico.blockchainist.contract.Transaction;

public class BlockchainState {
    
    private List<Transaction> blockchain;
    private AtomicInteger sequenceNumber;

    public BlockchainState() {
        this.blockchain = new ArrayList<>();
        this.sequenceNumber = new AtomicInteger(0);
    }

    public void addTransaction(Transaction transaction) {
        blockchain.add(transaction);
    }

    public int getSequenceNumber() {
        return this.sequenceNumber.incrementAndGet();
    }

}
