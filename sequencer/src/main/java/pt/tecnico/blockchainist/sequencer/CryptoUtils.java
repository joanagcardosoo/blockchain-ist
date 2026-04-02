package pt.tecnico.blockchainist.sequencer;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;

public class CryptoUtils {

    // Lê a chave privada do ficheiro .der gerado pelo nosso script mágico
    public static PrivateKey getPrivateKey(String entityId) throws Exception {
        byte[] keyBytes = Files.readAllBytes(Paths.get("src/main/resources", entityId + "_priv.der"));
        
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePrivate(spec);
    }

    // Assina os dados com a chave privada usando SHA256withRSA
    public static byte[] sign(PrivateKey privateKey, byte[] data) throws Exception {
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initSign(privateKey);
        sig.update(data);
        return sig.sign();
    }
}