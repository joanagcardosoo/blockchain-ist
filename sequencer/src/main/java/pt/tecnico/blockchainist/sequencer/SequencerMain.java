package pt.tecnico.blockchainist.sequencer;

import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import pt.tecnico.blockchainist.sequencer.service.SequencerServiceImpl;

public class SequencerMain {

    public static void main(String[] args) {

        // Parse arguments
		boolean debugFlag = false;
		int argOffset = 0;
		
		if (args.length > 0 && args[0].equals("-debug")) {
			debugFlag = true;
			argOffset = 1;
		}

		if (debugFlag) {
			System.err.printf("[DEBUG] Received %d arguments%n", args.length);
			for (int i = 0; i < args.length; i++) {
				System.err.printf("[DEBUG] arg[%d] = %s%n", i, args[i]);
			}
		}

		// Check arguments.
		if (args.length < 1 + argOffset) {
			System.err.println("Argument(s) missing!");
			System.err.println("Usage: SequencerMain [-debug] <port>");
			return;
		}

        int port = Integer.valueOf(args[argOffset]);
		final BindableService impl = new SequencerServiceImpl(debugFlag);

        // Create a new server to listen on port.
        Server server = ServerBuilder.forPort(port).addService(impl).build();
        // Start the server.
        try {
            server.start();
            if (debugFlag) {
                System.err.println("[DEBUG] Sequencer started on port " + port);
            }
            // Do not exit the main thread. Wait until server is terminated.
            server.awaitTermination();
        } catch (Exception e) {
            System.err.println("Sequencer failed: " + e.getMessage());
        }
    }
    
}
