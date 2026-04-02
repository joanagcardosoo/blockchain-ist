package pt.tecnico.blockchainist.node.service;

import pt.tecnico.blockchainist.node.domain.NodeState;
import pt.tecnico.blockchainist.node.CryptoUtils;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import pt.tecnico.blockchainist.contract.DeliverBlockRequest;
import pt.tecnico.blockchainist.contract.DeliverBlockResponse;
import pt.tecnico.blockchainist.contract.DeliverCurrentBlockIndexRequest;
import pt.tecnico.blockchainist.contract.DeliverCurrentBlockIndexResponse;
import pt.tecnico.blockchainist.contract.SequencerServiceGrpc;

import pt.tecnico.blockchainist.contract.Transaction;
import pt.tecnico.blockchainist.contract.Block;

import java.util.concurrent.TimeUnit;

public class NodeSequencerService {

    private final ManagedChannel channel;
    private final SequencerServiceGrpc.SequencerServiceBlockingStub stub;
    NodeState nodeState;
    private final boolean debug;
    private Thread requestBlockThread;

    public NodeSequencerService(String sequencerHost, int sequencerPort, NodeState nodeState, boolean debug) {
        String target = sequencerHost + ":" + sequencerPort;
        this.channel = ManagedChannelBuilder.forTarget(target).usePlaintext().build();
        this.stub = SequencerServiceGrpc.newBlockingStub(channel);
        this.nodeState = nodeState;
        this.debug = debug;
    }

    public SequencerServiceGrpc.SequencerServiceBlockingStub getStub() {
        return stub;
    }

    public BroadcastResponse broadcast(Transaction transaction) {

        if (debug) {
            System.err.println("[DEBUG] Sending transaction to sequencer");
        }

        BroadcastRequest request = BroadcastRequest.newBuilder()
            .setTransaction(transaction)
            .build();

        return stub.broadcast(request);
    }

    public DeliverBlockResponse deliverBlock() {

        if (debug) {
            System.err.println("[DEBUG] Requesting sequencer block");
        }

        DeliverBlockRequest request = DeliverBlockRequest.newBuilder()
            .setBlockIndex(nodeState.getNextBlockToExecute())
            .build();

        return stub.deliverBlock(request);
    }

    public DeliverCurrentBlockIndexResponse deliverCurrentBlockIndex() {

        if (debug) {
            System.err.println("[DEBUG] Requesting sequencer current block index");
        }

        DeliverCurrentBlockIndexRequest request = DeliverCurrentBlockIndexRequest.newBuilder().build();

        return stub.deliverCurrentBlockIndex(request);
    }

    public void getAndExecuteBlock() {

        Block block = deliverBlock().getBlock();
        
        // --- INÍCIO DA VERIFICAÇÃO DA ASSINATURA DO BLOCO ---
        try {
            Block unsignedBlock = block.toBuilder().clearSignature().build();
            byte[] messageBytes = unsignedBlock.toByteArray();
            byte[] signature = block.getSignature().toByteArray();
            
            // O signerId será "sequencer", então vai buscar o ficheiro sequencer_pub.der
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(block.getSignerId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                if (debug) {
                    System.err.println("[ERROR] Invalid signature for block index " + block.getIndex());
                }
                throw Status.UNAUTHENTICATED.withDescription("Invalid block signature from sequencer").asRuntimeException();
            }
            if (debug) {
                System.err.println("[DEBUG] Block " + block.getIndex() + " signature verified successfully!");
            }
        } catch (Exception e) {
            if (debug) {
                System.err.println("[ERROR] Failed to verify block signature: " + e.getMessage());
            }
            throw Status.UNAUTHENTICATED.withDescription("Failed to verify block signature").asRuntimeException();
        }
        // --- FIM DA VERIFICAÇÃO DA ASSINATURA DO BLOCO ---

        int blockSequenceNumber = block.getIndex();

        nodeState.addPendingBlock(blockSequenceNumber, block);

        nodeState.executePendingBlocks();

    }

    public void blocksPollingThread() {

        requestBlockThread = new Thread(() -> {
            while(!Thread.currentThread().isInterrupted()) {

                try {
                    getAndExecuteBlock();
                } catch (StatusRuntimeException e) {
                    if (debug) {
                        Status status = e.getStatus();
                        System.err.println("[DEBUG] Exception: "+ status.getDescription());
                    }
                }
            }
        });
        requestBlockThread.setDaemon(true);
        requestBlockThread.start();
    }

    public void recoverBlockchainState() {
        
        int currentBlockIndex = deliverCurrentBlockIndex().getCurrentBlockIndex();
        for (int i = 1 ; i < currentBlockIndex ; i++) {
            getAndExecuteBlock();
        }

    }

    /**
     * Shutdown the channel to the sequencer gracefully.
     */
    public void shutdown() {
        if (requestBlockThread != null) {
            requestBlockThread.interrupt();
        }
        try {
            channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
            if (debug) {
                System.err.println("[DEBUG] Sequencer connection closed successfully");
            }
        } catch (InterruptedException e) {
            if (debug) {
                System.err.println("[DEBUG] Error during sequencer shutdown: " + e.getMessage());
            }
            channel.shutdownNow();
        }
    }

}
