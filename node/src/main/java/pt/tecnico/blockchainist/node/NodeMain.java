package pt.tecnico.blockchainist.node;

import pt.tecnico.blockchainist.node.domain.NodeState;
import pt.tecnico.blockchainist.node.service.NodeSequencerService;
import pt.tecnico.blockchainist.node.service.HeaderServerInterceptor;
import pt.tecnico.blockchainist.node.service.NodeServiceImpl;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerInterceptors;

import java.util.Set;

public class NodeMain {

    private static int port;
    private static NodeState nodeState;
    private static NodeServiceImpl nodeService;
    private static NodeSequencerService nodeSequencerService;
    private static Server server;
    private static boolean debug = false;
    
    public static void main(String[] args) {
		// Parse arguments
		boolean debugFlag = false;
		int argOffset = 0;
		
		if (args.length > 0 && args[0].equals("-debug")) {
			debugFlag = true;
			argOffset = 1;
			debug = true;
		}

		if (debugFlag) {
			System.err.printf("[DEBUG] Received %d arguments%n", args.length);
			for (int i = 0; i < args.length; i++) {
				System.err.printf("[DEBUG] arg[%d] = %s%n", i, args[i]);
			}
		}

		// Check arguments.
		if (args.length < 3 + argOffset) {
			System.err.println("Argument(s) missing!");
			System.err.println("Usage: NodeMain [-debug] <port> <organization> <sequencerHost:sequencerPort>");
			return;
		}

        port = Integer.parseInt(args[argOffset]);
        String organization = args[argOffset + 1];
        String sequencerHost = args[argOffset + 2].split(":")[0];
        int sequencerPort = Integer.parseInt(args[argOffset + 2].split(":")[1]);

        Set<String> allowedUsers;
        try {
            allowedUsers = UserOrganizationRegistry.loadUsersForOrganization(organization);
            if (allowedUsers.isEmpty()) {
                System.err.println("No users configured for organization '" + organization + "' in users-organizations.txt");
                return;
            }
        } catch (Exception e) {
            System.err.println("Failed to load users-organizations.txt: " + e.getMessage());
            return;
        }


        nodeState = new NodeState(debug);
        nodeSequencerService = new NodeSequencerService(sequencerHost, sequencerPort, nodeState, debug);
        nodeService = new NodeServiceImpl(organization, allowedUsers, nodeSequencerService, nodeState, debug);

        // Create a new server to listen on port.
        server = ServerBuilder.forPort(port)
            .addService(ServerInterceptors.intercept(nodeService, new HeaderServerInterceptor()))
            .build();
        
        // Add shutdown hook to clean up resources
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            if (debug) {
                System.err.println("[DEBUG] Shutting down node...");
            }
            if (nodeService != null) {
                nodeService.shutdown();
            }
            if (server != null) {
                server.shutdown();
            }
            if (debug) {
                System.err.println("[DEBUG] Node shutdown complete");
            }
        }));

        nodeSequencerService.recoverBlockchainState();
        
        // Start the server.
        try {
            server.start();
            if (debug) {
                System.err.println("[DEBUG] Server started on port " + port);
            }

            // Start polling thread to request blocks from sequencer
            nodeSequencerService.blocksPollingThread();
            if (debug) {
                System.err.println("[DEBUG] Node started polling for blocks.");
            }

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
