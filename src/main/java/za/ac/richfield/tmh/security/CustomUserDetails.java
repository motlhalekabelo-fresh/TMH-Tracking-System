package za.ac.richfield.tmh.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;

public class CustomUserDetails implements UserDetails {
    private final Integer userId;
    private final Integer driverId;
    private final String username;
    private final String role;

    public CustomUserDetails(Integer userId, Integer driverId, String username, String role) {
        this.userId = userId;
        this.driverId = driverId;
        this.username = username;
        this.role = role;
    }

    public Integer getUserId() { return userId; }
    public Integer getDriverId() { return driverId; }
    public String getRole() { return role; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    @Override public String getPassword() { return ""; }
    @Override public String getUsername() { return username; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
