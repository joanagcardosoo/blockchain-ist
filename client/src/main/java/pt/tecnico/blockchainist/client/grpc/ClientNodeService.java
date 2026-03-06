package pt.tecnico.blockchainist.client.grpc;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import pt.tecnico.blockchainist.contract.CreateWalletRequest;
import pt.tecnico.blockchainist.contract.CreateWalletResponse;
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

    //@Override
    public CreateWalletResponse createWallet(String userId, String walletId, Integer nodeDelay) {
        
        CreateWalletRequest request = CreateWalletRequest.newBuilder()
            .setUserId(userId)
            .setWalletId(walletId)
            .setNodeDelay(nodeDelay)
            .build();

        return stub.createWallet(request);

    }

}
