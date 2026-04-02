package pt.tecnico.blockchainist.client;

import java.io.InputStream;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;

public class CryptoUtils {

    /**
     * Lê a chave privada de um utilizador a partir da pasta resources.
     */
    public static PrivateKey getPrivateKey(String userId) throws Exception {
        String keyFileName = userId + "_priv.der";
        
        // O ClassLoader vai procurar diretamente na raíz da pasta resources compilada
        InputStream keyStream = CryptoUtils.class.getClassLoader().getResourceAsStream(keyFileName);
        
        if (keyStream == null) {
            throw new RuntimeException("Não foi possível encontrar a chave: " + keyFileName);
        }

        byte[] keyBytes = keyStream.readAllBytes();
        keyStream.close();

        // Converte os bytes DER para um objeto PrivateKey do Java
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(spec);
    }

    /**
     * Assina um array de bytes usando a chave privada.
     */
    public static byte[] sign(PrivateKey privateKey, byte[] messageBytes) throws Exception {
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(messageBytes);
        return signature.sign();
    }
}