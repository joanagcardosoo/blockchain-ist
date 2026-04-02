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

import static io.grpc.Status.INVALID_ARGUMENT;
import static io.grpc.Status.NOT_FOUND;

import static io.grpc.Status.ALREADY_EXISTS;
import static io.grpc.Status.INTERNAL;
import static io.grpc.Status.UNAUTHENTICATED;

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

            // --- INÍCIO DA VERIFICAÇÃO DE ASSINATURA ---
            CreateWalletRequest requestWithoutSig = request.toBuilder().clearSignature().build();
            byte[] messageBytes = requestWithoutSig.toByteArray();
            byte[] signature = request.getSignature().toByteArray();
            
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(request.getUserId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                responseObserver.onError(UNAUTHENTICATED.withDescription("Invalid signature for CreateWallet").asRuntimeException());
                return;
            }
            // --- FIM DA VERIFICAÇÃO DE ASSINATURA ---

            // TODO: validar que a transacao vem de uma wallet do no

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
        try {
            if (debug) {
                System.err.println("[DEBUG] Received createWallet request for user: " + request.getUserId() + ", wallet: " + request.getWalletId());
            }

            // Apply node delay via Context (Metadata)
            Integer nodeDelay = HeaderServerInterceptor.DELAY_CONTEXT_KEY.get();
            if (nodeDelay != null && nodeDelay > 0) {
                Thread.sleep(nodeDelay * 1000L); 
            }

            // --- INÍCIO DA VERIFICAÇÃO DE ASSINATURA ---
            DeleteWalletRequest requestWithoutSig = request.toBuilder().clearSignature().build();
            byte[] messageBytes = requestWithoutSig.toByteArray();
            byte[] signature = request.getSignature().toByteArray();
            
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(request.getUserId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                responseObserver.onError(UNAUTHENTICATED.withDescription("Invalid signature for DeleteWallet").asRuntimeException());
                return;
            }
            // --- FIM DA VERIFICAÇÃO DE ASSINATURA ---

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

    /*@Override
    public void oldTransfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        String srcWalletId = request.getSrcWalletId();
        String dstWalletId = request.getDstWalletId();
        Long amount = request.getValue();
        
        if (amount <= 0) {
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

            // TODO: validate idClient

            String walletId = request.getSrcWalletId();

            if (nodeState.walletToBeModified(walletId)) { //isto pdoe ser uma flag
                // concurrent transfer ocurring
                
                //verify if valid transaction
                if (nodeState.getWalletById(walletId).getBalance() < amount) {
                    //transaction fails for current state
                    //TODO: want to be optimisic? yes - mandar para o sequenciador, no - abort transaction / VER ESTA DECISAO COM ELES
                }

                //TODO: force sequencer order to give answer right away

            }
            else {
                // transfer without concurrence
                nodeState.setWalletToBeModified(walletId);

                if (nodeState.getWalletById(walletId).getBalance() < amount) {
                    
                }
                //TODO: update amount ("local amount") - nao preciso porque iso e o caso em que nao ha transferencias concurrentes

                Transaction transaction = nodeState.createTransferTransaction(request);
                BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);
                TransferResponse response = TransferResponse.newBuilder().build(); // neste momento é possivel fazer logo isto porque as nossas respostas vao vazias -> mudar
                responseObserver.onNext(response);
                responseObserver.onCompleted();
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
    }*/

    @Override
    public void transfer(TransferRequest request, StreamObserver<TransferResponse> responseObserver) {
        String srcWalletId = request.getSrcWalletId();
        String dstWalletId = request.getDstWalletId();
        Long amount = request.getValue();
        String transactionId = request.getTransactionId();
        
        if (amount <= 0) {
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

            // --- INÍCIO DA VERIFICAÇÃO DE ASSINATURA ---
            TransferRequest requestWithoutSig = request.toBuilder().clearSignature().build();
            byte[] messageBytes = requestWithoutSig.toByteArray();
            byte[] signature = request.getSignature().toByteArray();
            
            // Na transferência, quem assina é o utilizador de origem
            java.security.PublicKey pubKey = CryptoUtils.getPublicKey(request.getSrcUserId());
            if (!CryptoUtils.verify(pubKey, messageBytes, signature)) {
                responseObserver.onError(UNAUTHENTICATED.withDescription("Invalid signature for Transfer").asRuntimeException());
                return;
            }
            // --- FIM DA VERIFICAÇÃO DE ASSINATURA ---

            // TODO: validar idClient

            // Create the transaction
            Transaction transaction = nodeState.createTransferTransaction(request);

            if (nodeState.getWalletById(srcWalletId).getBalance() >= amount) {
                // Transfer is valid for current state

                if (nodeState.walletsCauseConcurrency(srcWalletId, dstWalletId)) {
                    // Existing concurrent transfers

                    nodeState.registerWalletsToBeModified(srcWalletId, dstWalletId);
                    
                    nodeState.localTransfer(srcWalletId, dstWalletId, amount);
                    nodeState.addLocallyExecutedTransfer(transactionId);

                    Object lock = new Object();
                    synchronized(lock) {
                        nodeState.addPendingTransferToBeApplied(transaction, lock);
                        lock.wait();
                    }

                    BroadcastResponse broadcastResponse = nodeSequencerService.broadcast(transaction);

                    nodeState.releaseWalletsToBeModified(srcWalletId, dstWalletId);

                    // TODO: ver como fazer isto
                    PendingTransfer nextTransfer = nodeState.viewNextTransferToBeApplied();
                    if(nextTransfer!=null && (nextTransfer.transfer().getTransfer().getSrcWalletId().equals(srcWalletId) || 
                                        nextTransfer.transfer().getTransfer().getDstWalletId().equals(dstWalletId) ||
                                        nextTransfer.transfer().getTransfer().getSrcWalletId().equals(dstWalletId) ||
                                        nextTransfer.transfer().getTransfer().getDstWalletId().equals(srcWalletId))) {
                        synchronized(nextTransfer.lock()) {
                            nextTransfer.lock().notify();
                        }
                    }

                    // TODO: ver se e preciso acrescentar erros 
                    TransferResponse response = TransferResponse.newBuilder().build();
                    responseObserver.onNext(response);
                    responseObserver.onCompleted();
                }
                else {
                    // No concurrent transfers, respond to client right away

                    nodeState.registerWalletsToBeModified(srcWalletId, dstWalletId);
                    
                    nodeState.localTransfer(srcWalletId, dstWalletId, amount);
                    nodeState.addLocallyExecutedTransfer(transactionId);

                    TransferResponse response = TransferResponse.newBuilder().build();
                    responseObserver.onNext(response);
                    responseObserver.onCompleted();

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

                }  
            }
            else {
                // Transfer fails for current state due to unsuficient amount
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

                // TODO: acrescentar erro a response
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