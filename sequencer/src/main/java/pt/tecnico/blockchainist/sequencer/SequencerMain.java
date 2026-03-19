package pt.tecnico.blockchainist.sequencer;

import io.grpc.BindableService;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import pt.tecnico.blockchainist.sequencer.service.SequencerServiceImpl;

public class SequencerMain {

	private static final int DEFAULT_BLOCK_SIZE = 4;
	private static final int DEFAULT_BLOCK_TIME_SECONDS = 5;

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
		if (args.length < 1 + argOffset || args.length > 3 + argOffset) {
			System.err.println("Argument(s) missing!");
			System.err.println("Usage: SequencerMain [-debug] <port> [blockSize] [blockTimeSeconds]");
			return;
		}

		int port;
		int blockSizeLimit = DEFAULT_BLOCK_SIZE;
		int blockTimeLimitSeconds = DEFAULT_BLOCK_TIME_SECONDS;

		try {
			port = Integer.parseInt(args[argOffset]);

			if (args.length >= argOffset + 2) {
				blockSizeLimit = Integer.parseInt(args[argOffset + 1]);
			}
			if (args.length >= argOffset + 3) {
				blockTimeLimitSeconds = Integer.parseInt(args[argOffset + 2]);
			}
		} catch (NumberFormatException e) {
			System.err.println("Invalid numeric argument: " + e.getMessage());
			System.err.println("Usage: SequencerMain [-debug] <port> [blockSize] [blockTimeSeconds]");
			return;
		}

		if (blockSizeLimit <= 0 || blockTimeLimitSeconds <= 0) {
			System.err.println("Block size and block time must be positive integers.");
			return;
		}

		final SequencerServiceImpl impl = new SequencerServiceImpl(debugFlag, blockSizeLimit, blockTimeLimitSeconds);
		final BindableService bindableService = impl;

        // Create a new server to listen on port.
		Server server = ServerBuilder.forPort(port).addService(bindableService).build();

		Runtime.getRuntime().addShutdownHook(new Thread(() -> {
			impl.shutdown();
			server.shutdown();
		}));

        // Start the server.
        try {
            server.start();
            if (debugFlag) {
				System.err.println("[DEBUG] Sequencer started on port " + port
					+ " with blockSize=" + blockSizeLimit
					+ " blockTimeSeconds=" + blockTimeLimitSeconds);
            }
            // Do not exit the main thread. Wait until server is terminated.
            server.awaitTermination();
        } catch (Exception e) {
            System.err.println("Sequencer failed: " + e.getMessage());
		} finally {
			impl.shutdown();
        }
    }
    
}