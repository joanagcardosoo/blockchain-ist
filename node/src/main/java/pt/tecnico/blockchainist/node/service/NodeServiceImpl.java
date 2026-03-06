package pt.tecnico.blockchainist.node.service;

import pt.tecnico.blockchainist.node.domain.NodeState;

import pt.tecnico.blockchainist.contract.NodeServiceGrpc;
import pt.tecnico.blockchainist.contract.BroadcastRequest;
import pt.tecnico.blockchainist.contract.BroadcastResponse;
import pt.tecnico.blockchainist.contract.CreateWalletRequest;
import pt.tecnico.blockchainist.contract.CreateWalletResponse;
import pt.tecnico.blockchainist.contract.DeleteWalletRequest;
import pt.tecnico.blockchainist.contract.DeleteWalletResponse;
import pt.tecnico.blockchainist.contract.TransferRequest;
import pt.tecnico.blockchainist.contract.TransferResponse;
import pt.tecnico.blockchainist.contract.ReadBalanceRequest;
import pt.tecnico.blockchainist.contract.ReadBalanceResponse;
import pt.tecnico.blockchainist.contract.GetBlockchainStateRequest;
import pt.tecnico.blockchainist.contract.GetBlockchainStateResponse;
import pt.tecnico.blockchainist.contract.Transaction;

import io.grpc.stub.StreamObserver;

import static io.grpc.Status.INVALID_ARGUMENT;
import static io.grpc.Status.NOT_FOUND;

import io.grpc.StatusRuntimeException;

import static io.grpc.Status.FAILED_PRECONDITION;
import static io.grpc.Status.ALREADY_EXISTS;
import static io.grpc.Status.INTERNAL;

public class NodeServiceImpl extends NodeServiceGrpc.NodeServiceImplBase {

    NodeState nodeState;
    String organization;
    NodeSequencerService nodeSequencerService;

    public NodeServiceImpl(String organization, String sequencerHost, int sequencerPort) {
        this.nodeState = new NodeState();
        this.organization = organization;
        nodeSequencerService = new NodeSequencerService(sequencerHost, sequencerPort);
    }

    @Override
    public void createWallet(CreateWalletRequest request, StreamObserver<CreateWalletResponse> responseObserver) {
        try {
            String userId = request.getUserId();
            String walletId = request.getWalletId();
        
            System.out.println("Node state before creating wallet: " + nodeState);

            // Criar a transação
            Transaction transaction = nodeState.createCreateWalletTransaction(request);

            // Enviar a transação ao sequenciador
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);

            // TODO: entrega B, com varios nodes, usar o deliverTransaction para que cada node tenha uma copia local da blockchain

            // Guardar localmente a transacao

            //Executar transacao no node
            nodeState.createWallet(userId, walletId);
            System.out.println("Node state after creating wallet: " + nodeState);

            CreateWalletResponse response = CreateWalletResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (IllegalArgumentException e) {
            responseObserver.onError(ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    /*@Override
    public void createWallet(CreateWalletRequest request, StreamObserver<CreateWalletResponse> responseObserver) {
        try {
            String userId = request.getUserId();
            String walletId = request.getWalletId();
        
            System.out.println("Node state before creating wallet: " + nodeState);

            //Transaction transaction = nodeState.createCreateWalletTransaction(request);

            //try {
            //    BroadcastResponse sequencerResponse = sequencerService.getStub().broadcast(transaction);
                // FAZ ALGUMA CENA COM O SEQUENCE NUMBER
            //} catch (StatusRuntimeException e) {
            //    Status status = e.getStatus();
            //    System.out.println(status.getDescription());
            //}

            //nodeState.createWallet(userId, walletId);

            System.out.println("Node state after creating wallet: " + nodeState);

            CreateWalletResponse response = CreateWalletResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }*/

    @Override
    public void deleteWallet(DeleteWalletRequest request, StreamObserver<DeleteWalletResponse> responseObserver) {
        try {
            String userId = request.getUserId();
            String walletId = request.getWalletId();

            System.out.println("Node state before deleting wallet: " + nodeState);
            nodeState.deleteWallet(userId, walletId);
            System.out.println("Node state after deleting wallet: " + nodeState);

            DeleteWalletResponse response = DeleteWalletResponse.newBuilder().build();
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

    @Override
    public void transfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        try {
            String srcUserId = request.getSrcUserId();
            String srcWalletId = request.getSrcWalletId();
            String dstWalletId = request.getDstWalletId();
            Long amount = request.getValue();
            
            if (amount <= 0) {
                responseObserver.onError(INVALID_ARGUMENT
                    .withDescription("Transfer amount must be positive")
                    .asRuntimeException());
                return;
            }

            System.out.println("Node state before transfer: " + nodeState);
            nodeState.transfer(srcUserId, srcWalletId, dstWalletId, amount);
            System.out.println("Node state after transfer: " + nodeState);

            TransferResponse response = TransferResponse.newBuilder().build();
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

    @Override
    public void readBalance(ReadBalanceRequest request, StreamObserver<ReadBalanceResponse> responseObserver) {
        try {
            String walletId = request.getWalletId();

            System.out.println("Node state before reading balance: " + nodeState);
            long balance = nodeState.readBalance(walletId);
            System.out.println("Node state after reading balance: " + nodeState);

            ReadBalanceResponse response = ReadBalanceResponse.newBuilder().setBalance(balance).build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void getBlockchainState(GetBlockchainStateRequest request, StreamObserver<GetBlockchainStateResponse> responseObserver) {
        try {
            System.out.println("Getting blockchain state");
            
            GetBlockchainStateResponse response = GetBlockchainStateResponse.newBuilder()
                .addAllTransactions(nodeState.getBlockchainState())
                .build();
            
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }
}
