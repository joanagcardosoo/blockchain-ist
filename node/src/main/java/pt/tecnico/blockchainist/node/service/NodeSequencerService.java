package pt.tecnico.blockchainist.node.service;

import pt.tecnico.blockchainist.node.domain.NodeState;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import pt.tecnico.blockchainist.contract.DeliverBlockRequest;
import pt.tecnico.blockchainist.contract.DeliverBlockResponse;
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

    public void deliverBlock() {

        requestBlockThread = new Thread(() -> {
            while(!Thread.currentThread().isInterrupted()) {

                try {
                DeliverBlockRequest request = DeliverBlockRequest.newBuilder().setBlockIndex(nodeState.getNextBlockToExecute()).build();

                DeliverBlockResponse deliverBlockResponse = stub.deliverBlock(request);
                Block block = deliverBlockResponse.getBlock();
                int blockSequenceNumber = block.getIndex();

                nodeState.addPendingBlock(blockSequenceNumber, block);

                // execute transactions in ordered blocks and then notifying client threads
                nodeState.executePendingBlocks();

                Thread.sleep(1000); // como pedimos blocos por numero retirar, grpc ja da handle
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break; //end thread
                }

            }
        });
        requestBlockThread.setDaemon(true);
        requestBlockThread.start();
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
