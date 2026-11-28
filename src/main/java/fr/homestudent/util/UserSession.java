package fr.homestudent.util;

import fr.homestudent.model.User;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

public class UserSession {
    private final AtomicReference<User> currentUser = new AtomicReference<>();

    public void signIn(User user) {
        currentUser.set(user);
    }

    public Optional<User> currentUser() {
        return Optional.ofNullable(currentUser.get());
    }

    public void updateUser(User user) {
        currentUser.set(user);
    }

    public void signOut() {
        currentUser.set(null);
    }
}
