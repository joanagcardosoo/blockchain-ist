package pt.tecnico.blockchainist.sequencer.service;

import pt.tecnico.blockchainist.sequencer.domain.BlockchainState;
import pt.tecnico.blockchainist.contract.SequencerServiceGrpc;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import io.grpc.stub.StreamObserver;

import static io.grpc.Status.NOT_FOUND;
import static io.grpc.Status.FAILED_PRECONDITION;
import static io.grpc.Status.INTERNAL;

public class SequencerServiceImpl extends SequencerServiceGrpc.SequencerServiceImplBase {

    BlockchainState blockchainState = new BlockchainState();

    public void broadcast(BroadcastRequest request, StreamObserver<BroadcastResponse> responseObserver) {

        try {

            blockchainState.addTransaction(request.getTransaction());
            int sequenceNumber = blockchainState.getSequenceNumber();
            

            BroadcastResponse response = BroadcastResponse.newBuilder().setSequenceNumber(sequenceNumber).build();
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

}