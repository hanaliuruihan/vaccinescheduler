package scheduler.util;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Util {
    public static byte[] generateSalt() {
        byte[] salt = new byte[32];
        new SecureRandom().nextBytes(salt);
        return salt;
    }

    public static byte[] generateHash(String password, byte[] salt) {
        // Original terminal accounts used 16-byte salts and a 16-bit hash.
        boolean legacy = salt.length == 16;
        var spec = new PBEKeySpec(password.toCharArray(), salt,
                legacy ? 10 : 600_000, legacy ? 16 : 256);
        try {
            var factory = SecretKeyFactory.getInstance(legacy ? "PBKDF2WithHmacSHA1" : "PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }
}
