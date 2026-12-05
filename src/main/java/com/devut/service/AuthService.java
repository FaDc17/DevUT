package com.devut.service;

import com.devut.dto.LoginResult;
import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.UserRepository;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService implements InitializingBean {
    private final Map<String, RegisteredUser> registeredUsers = new ConcurrentHashMap<>();
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;

    public AuthService() {
        this.users = null;
        this.passwordEncoder = new BCryptPasswordEncoder();
    }

    @Autowired
    public AuthService(UserRepository users, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
    }

    public AuthService(UserRepository users) {
        this(users, new BCryptPasswordEncoder());
    }

    @Override
    public void afterPropertiesSet() {
        if (users == null) {
            return;
        }

        ArrayList<User> legacyUsers = new ArrayList<>();
        for (User user : users.findAll()) {
            if (user.getPassword() != null && !isBcryptHash(user.getPassword())) {
                user.setPassword(passwordEncoder.encode(user.getPassword()));
                legacyUsers.add(user);
            }
        }
        if (!legacyUsers.isEmpty()) {
            users.saveAll(legacyUsers);
        }
    }

    public LoginResult authenticate(String username, String password) {
        if (username == null || username.isBlank()) {
            return new LoginResult(false, false, null, "Ingresa tu usuario o correo.");
        }
        if (password == null || password.isBlank()) {
            return new LoginResult(false, false, null, "Ingresa tu contraseña.");
        }

        String normalizedUsername = username.trim().toLowerCase();
        RegisteredUser user = findUser(normalizedUsername);
        if (user != null && passwordEncoder.matches(password, user.password())) {
            return new LoginResult(true, user.role() == UserRole.ADMIN, user.name(), null);
        }
        return new LoginResult(false, false, null, "Usuario o contraseña incorrectos.");
    }

    public LoginResult validateRegistration(String firstName, String lastName, String email, String password, String repeatedPassword) {
        if (firstName != null && firstName.length() > 255 || lastName != null && lastName.length() > 255
                || password != null && password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
            return new LoginResult(false, false, null, "El nombre o la contraseña supera el tamaño permitido.");
        }
        if (firstName == null || firstName.isBlank() || lastName == null || lastName.isBlank()) {
            return new LoginResult(false, false, null, "Ingresa tu nombre y apellido.");
        }
        if (email == null || email.isBlank()) {
            return new LoginResult(false, false, null, "Ingresa tu correo electrónico.");
        }
        if (password == null || password.length() < 8
                || !password.matches(".*[A-Z].*")
                || !password.matches(".*\\d.*")
                || !password.matches(".*[^A-Za-z0-9].*")) {
            return new LoginResult(false, false, null,
                    "La contraseña debe tener mínimo 8 caracteres, una mayúscula, un número y un símbolo.");
        }
        if (!password.equals(repeatedPassword)) {
            return new LoginResult(false, false, null, "Las contraseñas no coinciden.");
        }

        String normalizedEmail = email.trim().toLowerCase();
        String cleanFirstName = firstName.trim();
        String cleanLastName = lastName.trim();
        if (users != null && users.findByEmail(normalizedEmail).isPresent()) {
            return new LoginResult(false, false, null, "Ya existe una cuenta con este correo.");
        }
        return new LoginResult(true, false, cleanFirstName + " " + cleanLastName, null);
    }

    // Only called after a successful email challenge, within the verification transaction.
    void createVerifiedAccount(String cleanFirstName, String cleanLastName, String normalizedEmail, String encodedPassword) {
        if (findUser(normalizedEmail) != null) throw new IllegalArgumentException("Ya existe una cuenta con este correo.");
        if (users == null) {
            registeredUsers.put(normalizedEmail, new RegisteredUser(
                    cleanFirstName, cleanLastName, normalizedEmail, encodedPassword, UserRole.USER));
        } else {
            User user = new User();
            user.setFirstName(cleanFirstName);
            user.setLastName(cleanLastName);
            user.setEmail(normalizedEmail);
            user.setPassword(encodedPassword);
            user.setRole(UserRole.USER);
            users.save(user);
        }
    }

    public UserProfile getProfile(String email) {
        RegisteredUser user = findUser(email == null ? "" : email.trim().toLowerCase());
        return user == null ? null : new UserProfile(user.firstName(), user.lastName(), user.email());
    }

    public User findUserEntity(String email) {
        if (users == null || email == null) return null;
        return users.findByEmail(email.trim().toLowerCase()).orElse(null);
    }

    public boolean updateProfile(String currentEmail, String firstName, String lastName, String email) {
        if (currentEmail == null || firstName == null || firstName.isBlank()
                || lastName == null || lastName.isBlank() || email == null || email.isBlank()) {
            return false;
        }
        String normalizedCurrentEmail = currentEmail.trim().toLowerCase();
        String normalizedEmail = email.trim().toLowerCase();
        // Changing an email requires its own verification flow. Keep the verified address here.
        if (!normalizedCurrentEmail.equals(normalizedEmail)) return false;
        if (users == null) {
            RegisteredUser current = registeredUsers.remove(normalizedCurrentEmail);
            if (current == null) return false;
            registeredUsers.put(normalizedEmail, new RegisteredUser(
                    firstName.trim(), lastName.trim(), normalizedEmail, current.password(), current.role()));
            return true;
        }
        User current = users.findByEmail(normalizedCurrentEmail).orElse(null);
        if (current == null) return false;
        if (!normalizedCurrentEmail.equals(normalizedEmail) && users.findByEmail(normalizedEmail).isPresent()) return false;
        current.setFirstName(firstName.trim());
        current.setLastName(lastName.trim());
        current.setEmail(normalizedEmail);
        users.save(current);
        return true;
    }

    private RegisteredUser findUser(String email) {
        if (users == null) {
            return registeredUsers.get(email);
        }
        return users.findByEmail(email).map(user -> new RegisteredUser(
                user.getFirstName(), user.getLastName(), user.getEmail(), user.getPassword(),
                user.getRole())).orElse(null);
    }

    public record UserProfile(String firstName, String lastName, String email) {}

    private boolean isBcryptHash(String value) {
        return value.matches("\\$2[aby]\\$\\d{2}\\$[./A-Za-z0-9]{53}");
    }

    private record RegisteredUser(String firstName, String lastName, String email, String password, UserRole role) {
        String name() { return firstName + " " + lastName; }
    }
}
