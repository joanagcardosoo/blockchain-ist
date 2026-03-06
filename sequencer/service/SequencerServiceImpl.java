package pt.tecnico.blockchainist.sequencer.service;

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