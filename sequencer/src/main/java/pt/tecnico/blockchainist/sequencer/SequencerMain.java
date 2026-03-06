package pt.tecnico.blockchainist.sequencer;

import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import pt.tecnico.blockchainist.sequencer.service.SequencerServiceImpl;

public class SequencerMain {

    public static void main(String[] args) {

        // Print received arguments.
		System.out.printf("Received %d arguments%n", args.length);
		for (int i = 0; i < args.length; i++) {
			System.out.printf("arg[%d] = %s%n", i, args[i]);
		}

		// Check arguments.
		if (args.length < 1) {
			System.err.println("Argument(s) missing!");
			return;
		}

        int port = Integer.valueOf(args[0]);
		final BindableService impl = new SequencerServiceImpl();

        // Create a new server to listen on port.
        Server server = ServerBuilder.forPort(port).addService(impl).build();
        // Start the server.
        try {
            server.start();
            System.out.println("Sequencer started");
            // Do not exit the main thread. Wait until server is terminated.
            server.awaitTermination();
        } catch (Exception e) {
            System.err.println("Sequencer failed: " + e.getMessage());
        }
    }
    
}
