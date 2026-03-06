package pt.tecnico.blockchainist.node;

import pt.tecnico.blockchainist.node.service.NodeServiceImpl;

import io.grpc.Server;
import io.grpc.ServerBuilder;

public class NodeMain {

    private static int port;
    private static NodeServiceImpl nodeService;
    private static Server server;
    
    public static void main(String[] args) {
		// Print received arguments.
		System.out.printf("Received %d arguments%n", args.length);
		for (int i = 0; i < args.length; i++) {
			System.out.printf("arg[%d] = %s%n", i, args[i]);
		}

		// Check arguments.
		if (args.length < 3) {
			System.err.println("Argument(s) missing!");
			return;
		}

		//port = Integer.valueOf(args[0]);
        port = Integer.parseInt(args[0]);
        // ver se nao ficava melhor declarar em cima
        String organization = args[1];
        String sequencerHost = args[2].split(":")[0];
        int sequencerPort = Integer.parseInt(args[2].split(":")[1]);

		//final BindableService impl = new NodeServiceImpl();
        nodeService = new NodeServiceImpl(organization, sequencerHost, sequencerPort);

        // Create a new server to listen on port.
        server = ServerBuilder.forPort(port).addService(nodeService).build();
        
        // Add shutdown hook to clean up resources
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("Shutting down node...");
            if (nodeService != null) {
                nodeService.shutdown();
            }
            if (server != null) {
                server.shutdown();
            }
            System.out.println("Node shutdown complete");
        }));
        
        // Start the server.
        try {
            server.start();
            System.out.println("Server started");
            // Do not exit the main thread. Wait until server is terminated.
            server.awaitTermination();
        } catch (Exception e) {
            System.err.println("Server failed: " + e.getMessage());
        } finally {
            // Ensure cleanup on normal termination
            if (nodeService != null) {
                nodeService.shutdown();
            }
        }
    }

}
