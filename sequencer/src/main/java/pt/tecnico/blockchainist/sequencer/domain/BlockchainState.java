package pt.tecnico.blockchainist.sequencer.domain;

import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import pt.tecnico.blockchainist.contract.Transaction;
import pt.tecnico.blockchainist.contract.Block;

public class BlockchainState {
    
    private AtomicInteger sequenceNumber; //??

    private List<Transaction> currentBlock; // block in construction
    private List<Block> blockchain;


    public BlockchainState() {
        this.currentBlock = new ArrayList<>();
        this.blockchain = new ArrayList<>();
        this.sequenceNumber = new AtomicInteger(0);
    }

    public void addTransaction(Transaction transaction) {
        currentBlock.add(transaction);
    }

    public int getSequenceNumber() {
        return this.sequenceNumber.incrementAndGet();
    }

    public void addBlock(Block block) {
        blockchain.add(block);
    }

    public Block getBlock() {
        return Block.newBuilder()
            .addAllTransactions(currentBlock)
            .build();
    }

}
