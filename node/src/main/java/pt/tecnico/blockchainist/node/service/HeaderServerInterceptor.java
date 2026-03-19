package pt.tecnico.blockchainist.node.service;

import io.grpc.Context;
import io.grpc.Contexts;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;

public class HeaderServerInterceptor implements ServerInterceptor {

    public static final Metadata.Key<String> DELAY_HEADER_KEY =
        Metadata.Key.of("node_delay", Metadata.ASCII_STRING_MARSHALLER);
    
    // A chave para aceder ao valor mais tarde na mochila do Context
    public static final Context.Key<Integer> DELAY_CONTEXT_KEY = Context.key("node_delay_context");

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
        ServerCall<ReqT, RespT> call,
        final Metadata requestHeaders,
        ServerCallHandler<ReqT, RespT> next) {
        
        String delayStr = requestHeaders.get(DELAY_HEADER_KEY);
        Integer delay = 0; // default 0

        if (delayStr != null) {
            try {
                delay = Integer.parseInt(delayStr);
            } catch (NumberFormatException e) {
                System.err.println("Aviso: Formato de delay inválido: " + delayStr);
            }
        }

        // Guarda o delay no Context para o NodeServiceImpl aceder depois
        Context context = Context.current().withValue(DELAY_CONTEXT_KEY, delay);
        return Contexts.interceptCall(context, call, requestHeaders, next);
    }
}