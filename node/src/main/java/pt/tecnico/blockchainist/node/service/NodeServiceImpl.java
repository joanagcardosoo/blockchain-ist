package pt.tecnico.blockchainist.node.service;

import pt.tecnico.blockchainist.node.domain.NodeState;
import pt.tecnico.blockchainist.node.domain.NodeState.PendingTransfer;
import pt.tecnico.blockchainist.node.CryptoUtils;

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

import static io.grpc.Status.NOT_FOUND;

import static io.grpc.Status.ALREADY_EXISTS;
import static io.grpc.Status.INTERNAL;
import static io.grpc.Status.PERMISSION_DENIED;
import static io.grpc.Status.UNAUTHENTICATED;

import java.util.Set;

public class NodeServiceImpl extends NodeServiceGrpc.NodeServiceImplBase {

    NodeState nodeState;
    String organization;
    Set<String> allowedUsers;
    NodeSequencerService nodeSequencerService;
    boolean debug;

    public NodeServiceImpl(String organization, Set<String> allowedUsers, NodeSequencerService nodeSequencerService, NodeState nodeState, boolean debug) {
        this.organization = organization;
        this.allowedUsers = Set.copyOf(allowedUsers);
        this.debug = debug;
        this.nodeState = nodeState;
        this.nodeSequencerService = nodeSequencerService;
    }

    private boolean isAuthorizedUser(String userId) {
        return allowedUsers.contains(userId);
    }

    private boolean denyIfUnauthorizedUser(String userId, String operation, StreamObserver<?> responseObserver) {
        if (isAuthorizedUser(userId)) {
            return false;
        }

        if (debug) {
            System.err.println("[DEBUG] Rejected " + operation + " from user '" + userId + "' in organization '" + organization + "'");
        }

        responseObserver.onError(
            PERMISSION_DENIED
                .withDescription("User '" + userId + "' does not belong to organization '" + organization + "'")
                .asRuntimeException()
        );
        return true;
    }

    public void shutdown() {
        if (nodeSequencerService != null) {
            nodeSequencerService.shutdown();
        }
    }

    public NodeSequencerService getNodeSequencerService() {
        return nodeSequencerService;
    }

    @Override
    public void createWallet(CreateWalletRequest request, StreamObserver<CreateWalletResponse> responseObserver) {
        try {
            if (debug) {
                System.err.println("[DEBUG] Received createWallet request for user: " + request.getUserId() + ", wallet: " + request.getWalletId());
            }

            if (denyIfUnauthorizedUser(request.getUserId(), "CreateWallet", responseObserver)) {
                return;
            }
            
            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            CreateWalletRequest requestWithoutSig = request.toBuilder().clearSignature().build();
            byte[] messageBytes = requestWithoutSig.toByteArray();
            byte[] signature = request.getSignature().toByteArray();
            
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(request.getUserId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                responseObserver.onError(UNAUTHENTICATED.withDescription("Invalid signature for CreateWallet").asRuntimeException());
                return;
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
    
    @Override
    public void deleteWallet(DeleteWalletRequest request, StreamObserver<DeleteWalletResponse> responseObserver) {
        String userId = request.getUserId();
        String walletId = request.getWalletId();

        try {
            if (debug) {
                System.err.println("[DEBUG] Received createWallet request for user: " + userId + ", wallet: " + walletId);
            }

            if (denyIfUnauthorizedUser(userId, "DeleteWallet", responseObserver)) {
                return;
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }  
          
            DeleteWalletRequest requestWithoutSig = request.toBuilder().clearSignature().build();
            byte[] messageBytes = requestWithoutSig.toByteArray();
            byte[] signature = request.getSignature().toByteArray();
            
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(request.getUserId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                responseObserver.onError(UNAUTHENTICATED.withDescription("Invalid signature for DeleteWallet").asRuntimeException());
                return;
            }
          
            if (nodeState.walletExists(walletId)) {
                nodeState.markWalletMayBeDeleted(walletId);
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

    @Override
    public void transfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        String userId = request.getSrcUserId();
        String srcWalletId = request.getSrcWalletId();
        String dstWalletId = request.getDstWalletId();
        Long amount = request.getValue();
        String transactionId = request.getTransactionId();

        try {
            if (debug) {
                System.err.println("[DEBUG] Received transfer request from " + srcWalletId + " to " + dstWalletId + ", amount: " + amount);
            }

            if (denyIfUnauthorizedUser(userId, "Transfer", responseObserver)) {
                return;
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            TransferRequest requestWithoutSig = request.toBuilder().clearSignature().build();
            byte[] messageBytes = requestWithoutSig.toByteArray();
            byte[] signature = request.getSignature().toByteArray();
            
            // Na transferência, quem assina é o utilizador de origem
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(request.getSrcUserId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                responseObserver.onError(UNAUTHENTICATED.withDescription("Invalid signature for Transfer").asRuntimeException());
                return;
            }

            if (amount <= 0) {
                responseObserver.onError(io.grpc.Status.INVALID_ARGUMENT.withDescription("Amount must be positive").asRuntimeException());
                return;
            }

            if (!nodeState.walletOwnedByUser(srcWalletId, userId)) {
                throw new IllegalStateException("User '" + userId + "' does not own source wallet '" + srcWalletId + "'");
            }

            // Create the transaction
            Transaction transaction = nodeState.createTransferTransaction(request);

            if (nodeState.walletExists(srcWalletId) && nodeState.walletExists(dstWalletId) && !nodeState.walletMayBeDeleted(srcWalletId) 
                    && !nodeState.walletMayBeDeleted(dstWalletId) && nodeState.hasSufficientBalance(srcWalletId, amount)) {
                // Transfer is valid for current state

                if (nodeState.walletsCauseConcurrency(srcWalletId, dstWalletId)) {
                    // Existing concurrent transfers

                    nodeState.registerWalletsToBeModified(srcWalletId, dstWalletId);
                    
                    nodeState.localTransfer(srcWalletId, dstWalletId, amount);
                    nodeState.addLocallyExecutedTransfer(transactionId);
 
                    TransferResponse response = TransferResponse.newBuilder().build();
                    responseObserver.onNext(response);
                    responseObserver.onCompleted();

                    Object lock = new Object();
                    synchronized(lock) {
                        nodeState.addPendingTransferToBeApplied(transaction, lock);
                        lock.wait();
                    }

                    nodeSequencerService.broadcast(transaction);

                    nodeState.releaseWalletsToBeModified(srcWalletId, dstWalletId);

                    PendingTransfer nextTransfer = nodeState.viewNextTransferToBeApplied();
                    if(nextTransfer!=null && (nextTransfer.transfer().getTransfer().getSrcWalletId().equals(srcWalletId) || 
                                        nextTransfer.transfer().getTransfer().getDstWalletId().equals(dstWalletId) ||
                                        nextTransfer.transfer().getTransfer().getSrcWalletId().equals(dstWalletId) ||
                                        nextTransfer.transfer().getTransfer().getDstWalletId().equals(srcWalletId))) {
                        synchronized(nextTransfer.lock()) {
                            nextTransfer.lock().notify();
                        }
                    }
                }
                else {
                    // No concurrent transfers, respond to client right away

                    nodeState.registerWalletsToBeModified(srcWalletId, dstWalletId);
                    
                    nodeState.localTransfer(srcWalletId, dstWalletId, amount);
                    nodeState.addLocallyExecutedTransfer(transactionId);

                    TransferResponse response = TransferResponse.newBuilder().build();
                    responseObserver.onNext(response);
                    responseObserver.onCompleted();

                    nodeSequencerService.broadcast(transaction);

                    nodeState.releaseWalletsToBeModified(srcWalletId, dstWalletId);

                    PendingTransfer nextTransfer = nodeState.viewNextTransferToBeApplied();
                    if(nextTransfer!=null && (nextTransfer.transfer().getTransfer().getSrcWalletId().equals(srcWalletId) || 
                                        nextTransfer.transfer().getTransfer().getDstWalletId().equals(dstWalletId) ||
                                        nextTransfer.transfer().getTransfer().getSrcWalletId().equals(dstWalletId) ||
                                        nextTransfer.transfer().getTransfer().getDstWalletId().equals(srcWalletId))) {
                        synchronized(nextTransfer.lock()) {
                            nextTransfer.lock().notify();
                        }
                    }

                }  
            }
            else {
                // Transfer fails for current state due to non existent wallet or unsuficient amount
                // Optimistic solution: resort to total ordering

                nodeState.registerWalletsToBeModified(srcWalletId, dstWalletId);

                // Send transaction to sequencer
                BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);

                nodeState.releaseWalletsToBeModified(srcWalletId, dstWalletId);

                PendingTransfer nextTransfer = nodeState.viewNextTransferToBeApplied();
                if(nextTransfer!=null && (nextTransfer.transfer().getTransfer().getSrcWalletId().equals(srcWalletId) || 
                                    nextTransfer.transfer().getTransfer().getDstWalletId().equals(dstWalletId) ||
                                    nextTransfer.transfer().getTransfer().getSrcWalletId().equals(dstWalletId) ||
                                    nextTransfer.transfer().getTransfer().getDstWalletId().equals(srcWalletId))) {
                    synchronized(nextTransfer.lock()) {
                        nextTransfer.lock().notify();
                    }
                }

                int transactionSequenceNumber = broadcastResponse.getTransactionSequenceNumber();

                // Wait for this transaction to be executed
                nodeState.waitForTransactionExecution(transactionSequenceNumber);

                TransferResponse response = TransferResponse.newBuilder().build();
                responseObserver.onNext(response);
                responseObserver.onCompleted();
            }
            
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
                Thread.sleep(nodeDelay * 1000L);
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