package pt.tecnico.blockchainist.sequencer.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import com.google.protobuf.ByteString; 
import pt.tecnico.blockchainist.sequencer.CryptoUtils;

import pt.tecnico.blockchainist.contract.Transaction;
import pt.tecnico.blockchainist.contract.Block;

public class BlockchainState {

    private final List<Block> blockchain;
    private final int blockSizeLimit;
    private final int blockTimeLimitSeconds;
    private final boolean debug;
    private final ScheduledExecutorService blockTimer;

    private List<Transaction> currentBlock;
    private int nextSequenceNumber;
    private int nextBlockIndex;
    private long timerGeneration;
    private ScheduledFuture<?> blockTimerTask;

    public BlockchainState(int blockSizeLimit, int blockTimeLimitSeconds, boolean debug) {
        if (blockSizeLimit <= 0) {
            throw new IllegalArgumentException("Block size limit must be positive");
        }
        if (blockTimeLimitSeconds <= 0) {
            throw new IllegalArgumentException("Block time limit must be positive");
        }

        this.currentBlock = new ArrayList<>();
        this.blockchain = new ArrayList<>();
        this.blockSizeLimit = blockSizeLimit;
        this.blockTimeLimitSeconds = blockTimeLimitSeconds;
        this.debug = debug;
        this.nextSequenceNumber = 1;
        this.nextBlockIndex = 1;
        this.timerGeneration = 0;
        this.blockTimerTask = null;

        this.blockTimer = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread timerThread = new Thread(runnable, "sequencer-block-timer");
            timerThread.setDaemon(true);
            return timerThread;
        });

        scheduleBlockTimerLocked();
    }

    public int getNextBlockIndex() {
        return nextBlockIndex;
    }

    public synchronized int addTransaction(Transaction transaction) {
        currentBlock.add(transaction);
        int assignedSequenceNumber = nextSequenceNumber++;

        if (currentBlock.size() >= blockSizeLimit) {
            closeCurrentBlock("size limit reached");
        }

        return assignedSequenceNumber;
    }

    public synchronized Block waitForBlock(int blockIndex) throws InterruptedException {
        if (blockIndex <= 0) {
            throw new IllegalArgumentException("Block index must be positive");
        }

        while (blockchain.size() < blockIndex) {
            wait();
        }

        return blockchain.get(blockIndex - 1);
    }

    public synchronized void shutdown() {
        if (blockTimerTask != null) {
            blockTimerTask.cancel(true);
        }
        blockTimer.shutdownNow();
    }

    private void closeBlockFromTimer(long generation) {
        synchronized (this) {
            // Ignore stale timer tasks that were superseded by a reset.
            if (generation != timerGeneration) {
                return;
            }

            if (currentBlock.isEmpty()) {
                if (debug) {
                    System.err.println("[DEBUG] Skipped closing empty block");
                }
                scheduleBlockTimerLocked();
                return;
            }

            closeCurrentBlock("timer expired");
        }
    }
  
    private void closeCurrentBlock(String reason) {
        try {
            // 1. Constrói o bloco "limpo" (sem assinatura, mas com o ID de quem vai assinar)
            Block unsignedBlock = Block.newBuilder()
                .setIndex(nextBlockIndex)
                .addAllTransactions(currentBlock)
                .setSignerId("sequencer") // Dizemos que foi o sequenciador a assinar
                .build();

            // 2. Transforma em bytes e vai buscar a chave privada
            byte[] messageBytes = unsignedBlock.toByteArray();
            java.security.PrivateKey privKey = CryptoUtils.getPrivateKey("sequencer");
            
            // 3. Assina os bytes
            byte[] signature = CryptoUtils.sign(privKey, messageBytes);

            // 4. Constrói o bloco final, juntando a assinatura
            Block closedBlock = unsignedBlock.toBuilder()
                .setSignature(ByteString.copyFrom(signature))
                .build();

            blockchain.add(closedBlock);

            if (debug) {
                System.err.println("[DEBUG] Closed and SIGNED block " + nextBlockIndex
                    + " with " + currentBlock.size() + " transaction(s): " + reason);
            }

            currentBlock = new ArrayList<>();
            nextBlockIndex++;
            notifyAll();
            scheduleBlockTimerLocked();

        } catch (Exception e) {
            System.err.println("[ERROR] Failed to sign block " + nextBlockIndex + ": " + e.getMessage());
            e.printStackTrace();
        }
    }

    private void scheduleBlockTimerLocked() {
        long generation = ++timerGeneration;

        if (blockTimerTask != null) {
            blockTimerTask.cancel(false);
        }

        blockTimerTask = blockTimer.schedule(
            () -> closeBlockFromTimer(generation),
            blockTimeLimitSeconds,
            TimeUnit.SECONDS
        );
    }

}