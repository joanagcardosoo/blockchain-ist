package pt.tecnico.blockchainist.node.service;

import pt.tecnico.blockchainist.node.domain.NodeState;

import pt.tecnico.blockchainist.contract.NodeServiceGrpc;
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

import static io.grpc.Status.FAILED_PRECONDITION;
import static io.grpc.Status.ALREADY_EXISTS;
import static io.grpc.Status.INTERNAL;

public class NodeServiceImpl extends NodeServiceGrpc.NodeServiceImplBase {

    NodeState nodeState;
    String organization;
    NodeSequencerService nodeSequencerService;
    boolean debug;

    public NodeServiceImpl(String organization, NodeSequencerService nodeSequencerService, NodeState nodeState, boolean debug) {
        this.organization = organization;
        this.debug = debug;
        this.nodeState = nodeState;
        this.nodeSequencerService = nodeSequencerService;
    }

    public void shutdown() {
        if (nodeSequencerService != null) {
            nodeSequencerService.shutdown();
        }
    }

    public NodeSequencerService getNodeSequencerService() {
        return nodeSequencerService;
    }

    //@Override
    public void oldCreateWallet(CreateWalletRequest request, StreamObserver<CreateWalletResponse> responseObserver) {
        try {
            if (debug) {
                System.err.println("[DEBUG] Received createWallet request for user: " + request.getUserId() + ", wallet: " + request.getWalletId());
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // Create the transaction
            Transaction transaction = nodeState.createCreateWalletTransaction(request);

            // Send transaction to sequencer
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
            int sequenceNumber = broadcastResponse.getTransactionSequenceNumber();

            // Add to pending transactions
            nodeState.addPendingTransaction(sequenceNumber, transaction);

            // Execute pending transactions in order
            nodeState.executePendingTransactions();

            // Wait for this transaction to be executed
            nodeState.waitForTransactionExecution(sequenceNumber);

            CreateWalletResponse response = CreateWalletResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (IllegalArgumentException e) {
            responseObserver.onError(ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for transaction execution").asRuntimeException());
        } catch (Exception e) {
            if (debug) {
                System.err.println("[DEBUG] Error during createWallet: " + e.getMessage());
                e.printStackTrace();
            }
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void createWallet(CreateWalletRequest request, StreamObserver<CreateWalletResponse> responseObserver) {
        try {
            if (debug) {
                System.err.println("[DEBUG] Received createWallet request for user: " + request.getUserId() + ", wallet: " + request.getWalletId());
            }
            
            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // Create the transaction
            Transaction transaction = nodeState.createCreateWalletTransaction(request);

            // Send transaction to sequencer
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
            int transactionSequenceNumber = broadcastResponse.getTransactionSequenceNumber();

            // Wait for this transaction to be executed
            nodeState.waitForTransactionExecution(transactionSequenceNumber);

            CreateWalletResponse response = CreateWalletResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (IllegalArgumentException e) {
            responseObserver.onError(ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for transaction execution").asRuntimeException());
        } catch (Exception e) {
            if (debug) {
                System.err.println("[DEBUG] Error during createWallet: " + e.getMessage());
                e.printStackTrace();
            }
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    //@Override
    public void oldDeleteWallet(DeleteWalletRequest request, StreamObserver<DeleteWalletResponse> responseObserver) {
        try {
            String userId = request.getUserId();
            String walletId = request.getWalletId();

            if (debug) {
                System.err.println("[DEBUG] Received deleteWallet request for user: " + userId + ", wallet: " + walletId);
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // Create the transaction
            Transaction transaction = nodeState.createDeleteWalletTransaction(request);

            // Send transaction to sequencer
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
            int sequenceNumber = broadcastResponse.getTransactionSequenceNumber();

            // Add to pending transactions
            nodeState.addPendingTransaction(sequenceNumber, transaction);

            // Execute pending transactions in order
            nodeState.executePendingTransactions();

            // Wait for this transaction to be executed
            nodeState.waitForTransactionExecution(sequenceNumber);

            DeleteWalletResponse response = DeleteWalletResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            responseObserver.onError(FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for transaction execution").asRuntimeException());
        } catch (Exception e) {
            if (debug) {
                System.err.println("[DEBUG] Error during deleteWallet: " + e.getMessage());
                e.printStackTrace();
            }
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void deleteWallet(DeleteWalletRequest request, StreamObserver<DeleteWalletResponse> responseObserver) {
        try {
            if (debug) {
                System.err.println("[DEBUG] Received createWallet request for user: " + request.getUserId() + ", wallet: " + request.getWalletId());
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // Create the transaction
            Transaction transaction = nodeState.createDeleteWalletTransaction(request);

            // Send transaction to sequencer
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
            int transactionSequenceNumber = broadcastResponse.getTransactionSequenceNumber();

            // Wait for this transaction to be executed
            nodeState.waitForTransactionExecution(transactionSequenceNumber);

            DeleteWalletResponse response = DeleteWalletResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (IllegalArgumentException e) {
            responseObserver.onError(ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for transaction execution").asRuntimeException());
        } catch (Exception e) {
            if (debug) {
                System.err.println("[DEBUG] Error during deleteWallet: " + e.getMessage());
                e.printStackTrace();
            }
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    //@Override
    public void oldTransfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        try {
            String srcWalletId = request.getSrcWalletId();
            String dstWalletId = request.getDstWalletId();
            Long amount = request.getValue();
            
            if (amount <= 0) {
                responseObserver.onError(INVALID_ARGUMENT
                    .withDescription("Transfer amount must be positive")
                    .asRuntimeException());
                return;
            }

            if (debug) {
                System.err.println("[DEBUG] Received transfer request from " + srcWalletId + " to " + dstWalletId + ", amount: " + amount);
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // Create the transaction
            Transaction transaction = nodeState.createTransferTransaction(request);

            // Send transaction to sequencer
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
            int sequenceNumber = broadcastResponse.getTransactionSequenceNumber();

            // Add to pending transactions
            nodeState.addPendingTransaction(sequenceNumber, transaction);

            // Execute pending transactions in order
            nodeState.executePendingTransactions();

            // Wait for this transaction to be executed
            nodeState.waitForTransactionExecution(sequenceNumber);

            TransferResponse response = TransferResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(NOT_FOUND.withDescription(e.getMessage()).asRuntimeException());
        } catch (IllegalStateException e) {
            responseObserver.onError(FAILED_PRECONDITION.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for transaction execution").asRuntimeException());
        } catch (Exception e) {
            if (debug) {
                System.err.println("[DEBUG] Error during transfer: " + e.getMessage());
                e.printStackTrace();
            }
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void transfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
            String srcWalletId = request.getSrcWalletId();
            String dstWalletId = request.getDstWalletId();
            Long amount = request.getValue();
            
            if (amount <= 0) { // FAZER AQUI OU NO SEQUENCER
                responseObserver.onError(INVALID_ARGUMENT
                    .withDescription("Transfer amount must be positive")
                    .asRuntimeException());
                return;
            }

        try {
            if (debug) {
                System.err.println("[DEBUG] Received transfer request from " + srcWalletId + " to " + dstWalletId + ", amount: " + amount);
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // Create the transaction
            Transaction transaction = nodeState.createTransferTransaction(request);

            // Send transaction to sequencer
            BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
            int transactionSequenceNumber = broadcastResponse.getTransactionSequenceNumber();

            // Wait for this transaction to be executed
            nodeState.waitForTransactionExecution(transactionSequenceNumber);

            TransferResponse response = TransferResponse.newBuilder().build();
            responseObserver.onNext(response);
            responseObserver.onCompleted();
            
        } catch (IllegalArgumentException e) {
            responseObserver.onError(ALREADY_EXISTS.withDescription(e.getMessage()).asRuntimeException());
        } catch (InterruptedException e) {
            responseObserver.onError(INTERNAL.withDescription("Interrupted while waiting for transaction execution").asRuntimeException());
        } catch (Exception e) {
            if (debug) {
                System.err.println("[DEBUG] Error during transfer: " + e.getMessage());
                e.printStackTrace();
            }
            responseObserver.onError(INTERNAL.withDescription("Internal error: " + e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void readBalance(ReadBalanceRequest request, StreamObserver<ReadBalanceResponse> responseObserver) {
        try {
            String walletId = request.getWalletId();

            if (debug) {
                System.err.println("[DEBUG] Received readBalance request for wallet: " + walletId);
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); // Lembra-te dos milissegundos!
            }

            long balance = nodeState.readBalance(walletId);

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
            if (debug) {
                System.err.println("[DEBUG] Received getBlockchainState request");
            }
            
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
