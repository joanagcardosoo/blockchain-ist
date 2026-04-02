package pt.tecnico.blockchainist.node;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class UserOrganizationRegistry {

    private static final Path USERS_FILE = Path.of("src/main/resources/users-organizations.txt");

    private UserOrganizationRegistry() {
    }

    public static Set<String> loadUsersForOrganization(String organization) throws IOException {
        List<String> lines = Files.readAllLines(USERS_FILE, StandardCharsets.UTF_8);
        Set<String> users = new HashSet<>();

        for (String rawLine : lines) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }

            String[] parts = line.split(",");
            if (parts.length != 2) {
                throw new IllegalArgumentException("Invalid users file line: '" + rawLine + "'");
            }

            String userPart = parts[0].trim();
            String organizationPart = parts[1].trim();
            if (!userPart.startsWith("Utilizador:") || !organizationPart.startsWith("organização:")) {
                throw new IllegalArgumentException("Invalid users file line: '" + rawLine + "'");
            }

            String user = userPart.substring("Utilizador:".length()).trim();
            String userOrganization = organizationPart.substring("organização:".length()).trim();
            if (organization.equals(userOrganization)) {
                users.add(user);
            }
        }

        return users;
    }
}
