package pt.tecnico.blockchainist.node.service;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import pt.tecnico.blockchainist.contract.SequencerServiceGrpc;

import pt.tecnico.blockchainist.contract.Transaction;

import java.util.concurrent.TimeUnit;

public class NodeSequencerService {

    private final ManagedChannel channel;
    private final SequencerServiceGrpc.SequencerServiceBlockingStub stub;

    public NodeSequencerService(String sequencerHost, int sequencerPort) {
        String target = sequencerHost + ":" + sequencerPort;
        this.channel = ManagedChannelBuilder.forTarget(target).usePlaintext().build();
        this.stub = SequencerServiceGrpc.newBlockingStub(channel);
    }

    public SequencerServiceGrpc.SequencerServiceBlockingStub getStub() {
        return stub;
    }

    public BroadcastResponse broadcast(Transaction transaction) {

        BroadcastRequest request = BroadcastRequest.newBuilder()
            .setTransaction(transaction)
            .build();

        return stub.broadcast(request);
    }

    /**
     * Shutdown the channel to the sequencer gracefully.
     */
    public void shutdown() {
        try {
            channel.shutdown().awaitTermination(5, TimeUnit.SECONDS);
            System.out.println("Sequencer connection closed successfully");
        } catch (InterruptedException e) {
            System.err.println("Error during sequencer shutdown: " + e.getMessage());
            channel.shutdownNow();
        }
    }

}
