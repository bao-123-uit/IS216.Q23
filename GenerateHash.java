import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

public class GenerateHash {
    public static void main(String[] args) {
        BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);
        String password = "Admin@123";
        String hash = encoder.encode(password);
        System.out.println("Password: " + password);
        System.out.println("BCrypt Hash: " + hash);
        System.out.println("Verify: " + encoder.matches(password, hash));

        // Also verify the old hash from seed data
        String oldHash = "$2a$12$LQv3c1yqBWVHxkd0LHAkCOYz6TtxMQJqhN8/X4.Kj.HhOJ4z4N7Hy";
        System.out.println("\nOld hash from seed: " + oldHash);
        System.out.println("Old hash matches 'Admin@123': " + encoder.matches(password, oldHash));
    }
}
