package pt.tecnico.blockchainist.sequencer.service;

import pt.tecnico.blockchainist.sequencer.domain.BlockchainState;
import pt.tecnico.blockchainist.contract.SequencerServiceGrpc;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import pt.tecnico.blockchainist.contract.DeliverBlockRequest;
import pt.tecnico.blockchainist.contract.DeliverBlockResponse;
import pt.tecnico.blockchainist.contract.DeliverCurrentBlockIndexRequest;
import pt.tecnico.blockchainist.contract.DeliverCurrentBlockIndexResponse;
import pt.tecnico.blockchainist.contract.Block;
import io.grpc.stub.StreamObserver;

import static io.grpc.Status.INTERNAL;
import static io.grpc.Status.INVALID_ARGUMENT;

public class SequencerServiceImpl extends SequencerServiceGrpc.SequencerServiceImplBase {

    private final BlockchainState blockchainState;
    private final boolean debug;

    public SequencerServiceImpl(boolean debug, int blockSizeLimit, int blockTimeLimitSeconds) {
        this.blockchainState = new BlockchainState(blockSizeLimit, blockTimeLimitSeconds, debug);
        this.debug = debug;
    }

    public void shutdown() {
        blockchainState.shutdown();
    }

    @Override
    public void broadcast(BroadcastRequest request, StreamObserver<BroadcastResponse> responseObserver) {

        try {

            if (debug) {
                System.err.println("[DEBUG] Received broadcast request from node");
            }

            int sequenceNumber = blockchainState.addTransaction(request.getTransaction());

            BroadcastResponse response = BroadcastResponse.newBuilder().setTransactionSequenceNumber(sequenceNumber).build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void deliverBlock(DeliverBlockRequest request, StreamObserver<DeliverBlockResponse> responseObserver) {

        try {
            int blockIndex = request.getBlockIndex();
            if (blockIndex <= 0) {
                responseObserver.onError(INVALID_ARGUMENT
                    .withDescription("Block index must be positive")
                    .asRuntimeException());
                return;
            }

            Block block = blockchainState.waitForBlock(blockIndex);

            DeliverBlockResponse response = DeliverBlockResponse.newBuilder().setBlock(block).build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();

            if (debug) {
                System.err.println("[DEBUG] Sent block " + block.getIndex() + " to node");
            }
        } catch (IllegalArgumentException e) {
            responseObserver.onError(INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for block").asRuntimeException());
        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }

    }

    @Override
    public void deliverCurrentBlockIndex(DeliverCurrentBlockIndexRequest request, StreamObserver<DeliverCurrentBlockIndexResponse> responseObserver) {

        try {

            if (debug) {
                System.err.println("[DEBUG] Received DeliverCurrentBlockIndex request from node");
            }

            int currentBlockIndex = blockchainState.getNextBlockIndex();

            DeliverCurrentBlockIndexResponse response = DeliverCurrentBlockIndexResponse.newBuilder().setCurrentBlockIndex(currentBlockIndex).build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();

        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }


}