package pt.tecnico.blockchainist.node;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;

public class CryptoUtils {

    // Lê a chave pública do ficheiro .der do utilizador
    public static PublicKey getPublicKey(String userId) throws Exception {
        // A lontrinha corrigiu o caminho! Aponta diretamente para os resources gerados pelo script
        byte[] keyBytes = Files.readAllBytes(Paths.get("src/main/resources", userId + "_pub.der"));
        
        X509EncodedKeySpec spec = new X509EncodedKeySpec(keyBytes);
        KeyFactory kf = KeyFactory.getInstance("RSA");
        return kf.generatePublic(spec);
    }

    // Verifica se a assinatura bate certo com os dados usando a chave pública
    public static boolean verify(PublicKey publicKey, byte[] data, byte[] signature) throws Exception {
        Signature sig = Signature.getInstance("SHA256withRSA");
        sig.initVerify(publicKey);
        sig.update(data);
        return sig.verify(signature);
    }
}