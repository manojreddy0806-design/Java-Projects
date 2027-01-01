package com.manoj.login.auth;

import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/** A person who can log in. Spring Security reads it through UserDetails to check the password. */
public record Account(long id, String email, String name, String passwordHash, Role role, boolean active)
        implements UserDetails {

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return passwordHash;
    }

    /** Leaves out the password hash, so it cannot end up in a log. */
    @Override
    public String toString() {
        return "Account " + id + " (" + role + ")";
    }
}
