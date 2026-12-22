package com.claimit.security;

import com.claimit.domain.Enums.Role;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.List;

/** The signed-in user, available in controllers through @AuthenticationPrincipal. */
public class AppUser extends User {
    private final Long id;
    private final Role role;

    public AppUser(com.claimit.entity.User user) {
        super(user.getEmail(), user.getPasswordHash(), user.isEnabled(), true, true, true,
                List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name())));
        this.id = user.getId();
        this.role = user.getRole();
    }

    public Long id() { return id; }

    public Role role() { return role; }
}
