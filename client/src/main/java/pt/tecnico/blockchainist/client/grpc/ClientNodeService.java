package pt.tecnico.blockchainist.client.grpc;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import pt.tecnico.blockchainist.contract.NodeServiceGrpc;

public class ClientNodeService {

    private String host;
    private int port;
    private String organization;
    private final ManagedChannel channel;
    private final NodeServiceGrpc.NodeServiceBlockingStub stub;

    public ClientNodeService(String host, int port, String organization) {
        this.host = host;
        this.port = port;
        this.organization = organization;

        String target = host + ":" + port;
        this.channel = ManagedChannelBuilder.forTarget(target).usePlaintext().build();
        this.stub = NodeServiceGrpc.newBlockingStub(channel);
    }

    public NodeServiceGrpc.NodeServiceBlockingStub getStub(){
        return stub;
    }

    //createWallet

}
