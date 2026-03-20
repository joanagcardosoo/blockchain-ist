package pt.tecnico.blockchainist.sequencer.service;

import pt.tecnico.blockchainist.sequencer.domain.BlockchainState;
import pt.tecnico.blockchainist.contract.SequencerServiceGrpc;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import pt.tecnico.blockchainist.contract.DeliverBlockRequest;
import pt.tecnico.blockchainist.contract.DeliverBlockResponse;
import io.grpc.stub.StreamObserver;

import static io.grpc.Status.NOT_FOUND;
import static io.grpc.Status.FAILED_PRECONDITION;
import static io.grpc.Status.INTERNAL;

public class SequencerServiceImpl extends SequencerServiceGrpc.SequencerServiceImplBase {

    BlockchainState blockchainState;
    boolean debug;

    public SequencerServiceImpl(boolean debug) {
        this.blockchainState = new BlockchainState();
        this.debug = debug;
    }

    public void broadcast(BroadcastRequest request, StreamObserver<BroadcastResponse> responseObserver) {

        try {

            if (debug) {
                System.err.println("[DEBUG] Received broadcast request from node");
            }

            blockchainState.addTransaction(request.getTransaction());
            int sequenceNumber = blockchainState.getSequenceNumber();
            

            BroadcastResponse response = BroadcastResponse.newBuilder().setTransactionSequenceNumber(sequenceNumber).build(); // orbigado a dar resposta?
            responseObserver.onNext(response);
            responseObserver.onCompleted();


        } catch (IllegalArgumentException e) {
            responseObserver.onError(NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            responseObserver.onError(FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    public void deliverBlock(DeliverBlockRequest request, StreamObserver<DeliverBlockResponse> responseObserver) {

        try {

            // if block is ready // bloqueio ate bloco tar pronto

            DeliverBlockResponse response = DeliverBlockResponse.newBuilder().setBlock(blockchainState.getBlock()).build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();

            if (debug) {
                System.err.println("[DEBUG] Sent block to node");
            }

        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }

    }

}