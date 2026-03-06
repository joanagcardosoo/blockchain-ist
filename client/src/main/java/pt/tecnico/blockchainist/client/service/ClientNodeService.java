package pt.tecnico.blockchainist.client.service;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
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

    private final ManagedChannel channel;
    private final NodeServiceGrpc.NodeServiceBlockingStub stub;

    public ClientNodeService(String nodeHost, int nodePort, String organization) {
        String target = nodeHost + ":" + nodePort;
        this.channel = ManagedChannelBuilder.forTarget(target).usePlaintext().build();
        this.stub = NodeServiceGrpc.newBlockingStub(channel);
    }

    public NodeServiceGrpc.NodeServiceBlockingStub getStub() {
        return stub;
    }

    public void shutdown() {
        channel.shutdown();
    }

    public CreateWalletResponse createWallet(String userId, String walletId, Integer nodeDelay) {
        
        CreateWalletRequest request = CreateWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setNodeDelay(nodeDelay)
            .build();

        return stub.createWallet(request);
    }

    public DeleteWalletResponse deleteWallet(String userId, String walletId, Integer nodeDelay) {

        DeleteWalletRequest request = DeleteWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setNodeDelay(nodeDelay)
            .build();

        return stub.deleteWallet(request);
    }

    public ReadBalanceResponse readBalance(String walletId, Integer nodeDelay) {

        ReadBalanceRequest request = ReadBalanceRequest.newBuilder()
            .setWalletId(walletId)
            .setNodeDelay(nodeDelay)
            .build();

        return stub.readBalance(request);
    }

    public TransferResponse transfer(String sourceUserId, String sourceWalletId, String destinationWalletId, Long amount, Integer nodeDelay) {


        TransferRequest request = TransferRequest.newBuilder()
            .setSrcUserId(sourceUserId)
            .setSrcWalletId(sourceWalletId)
            .setDstWalletId(destinationWalletId)
            .setValue(amount)
            .setNodeDelay(nodeDelay)
            .build();

        return stub.transfer(request);
    }

    public GetBlockchainStateResponse getBlockchainState() {

        GetBlockchainStateRequest request = GetBlockchainStateRequest.newBuilder()
            .build();

        return stub.getBlockchainState(request);
    }

}
