package pt.tecnico.blockchainist.client;

import java.util.ArrayList;

import pt.tecnico.blockchainist.client.service.ClientNodeService;

public class ClientMain {

    public static void main(String[] args) {

        System.out.println(ClientMain.class.getSimpleName());

        // Parse debug flag
        boolean debugFlag = false;
        int argOffset = 0;
        
        if (args.length > 0 && args[0].equals("-debug")) {
            debugFlag = true;
            argOffset = 1;
        }
        // check arguments
        if (args.length < 1 + argOffset) {
            System.err.println("Argument(s) missing!");
            printUsage();
            return;
        }

        // parse arguments
        ArrayList<ClientNodeService> nodes = new ArrayList<>(args.length - argOffset);
        for (int i = argOffset; i < args.length; i++) {
            String arg = args[i];
            String[] split = arg.split(":");
            if (split.length != 3) {
                System.err.println("Invalid argument: " + arg);
                printUsage();
                return;
            }
            String host = split[0];
            int port = -1;
            try {
                port = Integer.parseInt(split[1]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port (" + split[1] + ") in argument: " + arg);
                printUsage();
                return;
            }
            if (port > 65535 || port < 0) {
                System.err.println("Port number out of range (0-65535): " + port);
                printUsage();
                return;
            }
            String organization = split[2];

            nodes.add(new ClientNodeService(host, port, organization));
        }

        CommandProcessor processor = new CommandProcessor(nodes, debugFlag);
        processor.userInputLoop();
    }

    private static void printUsage() {
        System.err.println("Usage: mvn exec:java -Dexec.args=\"[-debug] <host>:<port>:<organization> [<host>:<port>:<organization> ...]\"");
    }
}