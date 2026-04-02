package pt.tecnico.blockchainist.client.service;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.StreamObserver;
import io.grpc.Metadata;
import io.grpc.stub.MetadataUtils;
import java.util.concurrent.TimeUnit;

import com.google.protobuf.ByteString;
import pt.tecnico.blockchainist.client.CryptoUtils;

import pt.tecnico.blockchainist.contract.CreateWalletRequest;
import pt.tecnico.blockchainist.contract.CreateWalletResponse;
import pt.tecnico.blockchainist.contract.DeleteWalletRequest;
import pt.tecnico.blockchainist.contract.DeleteWalletResponse;
import pt.tecnico.blockchainist.contract.ReadBalanceRequest;
import pt.tecnico.blockchainist.contract.ReadBalanceResponse;
import pt.tecnico.blockchainist.contract.TransferRequest;
import pt.tecnico.blockchainist.contract.TransferResponse;
import pt.tecnico.blockchainist.contract.GetBlockchainStateRequest;
import pt.tecnico.blockchainist.contract.GetBlockchainStateResponse;
import pt.tecnico.blockchainist.contract.NodeServiceGrpc;

public class ClientNodeService {
    private static final int TIMEOUT_MARGIN = 15;

    private final ManagedChannel channel;
    private final NodeServiceGrpc.NodeServiceBlockingStub blockingStub;
    private final NodeServiceGrpc.NodeServiceStub nonBlockingStub;

    public ClientNodeService(String nodeHost, int nodePort, String organization) {
        String target = nodeHost + ":" + nodePort;
        this.channel = ManagedChannelBuilder.forTarget(target).usePlaintext().build();
        this.blockingStub = NodeServiceGrpc.newBlockingStub(channel);
        this.nonBlockingStub = NodeServiceGrpc.newStub(channel);
    }

    public NodeServiceGrpc.NodeServiceBlockingStub getBlockingStub() {
        return blockingStub;
    }

    public NodeServiceGrpc.NodeServiceStub getNonBlockingStub() {
        return nonBlockingStub;
    }

    public void shutdown() {
        channel.shutdown();
    }

    // --- FUNÇÃO AUXILIAR PARA ASSINATURA ---
    private byte[] signRequest(String userId, byte[] messageBytes) {
        try {
            return CryptoUtils.sign(CryptoUtils.getPrivateKey(userId), messageBytes);
        } catch (RuntimeException e) {
            throw new RuntimeException(e.getMessage(), e);
        } catch (Exception e) {
            throw new RuntimeException("Could not sign request for user '" + userId + "': " + e.getMessage(), e);
        }
    }

    public CreateWalletResponse createWallet(String userId, String walletId, String transactionId, Integer nodeDelay) {
        
        CreateWalletRequest requestWithoutSig = CreateWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setTransactionId(transactionId)
            .build();

        byte[] signature = signRequest(userId, requestWithoutSig.toByteArray());
        CreateWalletRequest request = requestWithoutSig.toBuilder()
            .setSignature(ByteString.copyFrom(signature))
            .build();

        return attachDelay(blockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .createWallet(request);
    }

    public void createWalletNonBlocking(String userId, String walletId, String transactionId, Integer nodeDelay, StreamObserver<CreateWalletResponse> observer) {
        
        CreateWalletRequest requestWithoutSig = CreateWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setTransactionId(transactionId)
            .build();

        byte[] signature = signRequest(userId, requestWithoutSig.toByteArray());
        CreateWalletRequest request = requestWithoutSig.toBuilder()
            .setSignature(ByteString.copyFrom(signature))
            .build();

        attachDelay(nonBlockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .createWallet(request, observer);
    }

    public DeleteWalletResponse deleteWallet(String userId, String walletId, String transactionId, Integer nodeDelay) {

        DeleteWalletRequest requestWithoutSig = DeleteWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setTransactionId(transactionId)
            .build();

        byte[] signature = signRequest(userId, requestWithoutSig.toByteArray());
        DeleteWalletRequest request = requestWithoutSig.toBuilder()
            .setSignature(ByteString.copyFrom(signature))
            .build();

        return attachDelay(blockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .deleteWallet(request);
    }

    public void deleteWalletNonBlocking(String userId, String walletId, String transactionId, Integer nodeDelay, StreamObserver<DeleteWalletResponse> observer) {
        
        DeleteWalletRequest requestWithoutSig = DeleteWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setTransactionId(transactionId)
            .build();

        byte[] signature = signRequest(userId, requestWithoutSig.toByteArray());
        DeleteWalletRequest request = requestWithoutSig.toBuilder()
            .setSignature(ByteString.copyFrom(signature))
            .build();

        attachDelay(nonBlockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + 3, TimeUnit.SECONDS)
                .deleteWallet(request, observer);
    }

    public ReadBalanceResponse readBalance(String walletId, Integer nodeDelay) {

        ReadBalanceRequest request = ReadBalanceRequest.newBuilder()
            .setWalletId(walletId)
            .build();

        return attachDelay(blockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .readBalance(request);
    }

    public void readBalanceNonBlocking(String walletId, Integer nodeDelay, StreamObserver<ReadBalanceResponse> observer) {
        
        ReadBalanceRequest request = ReadBalanceRequest.newBuilder()
            .setWalletId(walletId)
            .build();

        attachDelay(nonBlockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .readBalance(request, observer);
    }

    public TransferResponse transfer(String sourceUserId, String sourceWalletId, String destinationWalletId, Long amount, String transactionId, Integer nodeDelay) {

        TransferRequest requestWithoutSig = TransferRequest.newBuilder()
            .setSrcUserId(sourceUserId)
            .setSrcWalletId(sourceWalletId)
            .setDstWalletId(destinationWalletId)
            .setValue(amount)
            .setTransactionId(transactionId)
            .build();

        byte[] signature = signRequest(sourceUserId, requestWithoutSig.toByteArray());
        TransferRequest request = requestWithoutSig.toBuilder()
            .setSignature(ByteString.copyFrom(signature))
            .build();

        return attachDelay(blockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .transfer(request);
    }

    public void transferNonBlocking(String sourceUserId, String sourceWalletId, String destinationWalletId, Long amount, String transactionId, Integer nodeDelay, StreamObserver<TransferResponse> observer) {

        TransferRequest requestWithoutSig = TransferRequest.newBuilder()
            .setSrcUserId(sourceUserId)
            .setSrcWalletId(sourceWalletId)
            .setDstWalletId(destinationWalletId)
            .setValue(amount)
            .setTransactionId(transactionId)
            .build();

        byte[] signature = signRequest(sourceUserId, requestWithoutSig.toByteArray());
        TransferRequest request = requestWithoutSig.toBuilder()
            .setSignature(ByteString.copyFrom(signature))
            .build();

        attachDelay(nonBlockingStub, nodeDelay)
                .withDeadlineAfter(nodeDelay + TIMEOUT_MARGIN, TimeUnit.SECONDS)
                .transfer(request, observer);
    }

    public GetBlockchainStateResponse getBlockchainState() {

        GetBlockchainStateRequest request = GetBlockchainStateRequest.newBuilder()
            .build();

        return blockingStub.getBlockchainState(request);
    }

    public void getBlockchainStateNonBlocking(StreamObserver<GetBlockchainStateResponse> observer) {

        GetBlockchainStateRequest request = GetBlockchainStateRequest.newBuilder()
            .build();

        nonBlockingStub.getBlockchainState(request, observer);
    }

    private <T extends io.grpc.stub.AbstractStub<T>> T attachDelay(T stub, Integer delay) {
        Metadata metadata = new Metadata();
        Metadata.Key<String> delayKey = Metadata.Key.of("node_delay", Metadata.ASCII_STRING_MARSHALLER);
        metadata.put(delayKey, String.valueOf(delay));
        return stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(metadata));
    }

}