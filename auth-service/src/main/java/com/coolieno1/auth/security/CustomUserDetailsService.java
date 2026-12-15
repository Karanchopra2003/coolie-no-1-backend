
package com.coolieno1.auth.security;

import com.coolieno1.auth.document.User;
import com.coolieno1.auth.repository.UserRepository;
import com.coolieno1.auth.enums.UserStatus;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String userId)
            throws UsernameNotFoundException {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new UsernameNotFoundException("User not found")
                );

        boolean accountActive = user.getStatus() == UserStatus.ACTIVE;

        return org.springframework.security.core.userdetails.User
                .withUsername(user.getId())
                .password(
                        user.getPasswordHash() == null
                                ? ""
                                : user.getPasswordHash()
                )
                .authorities("ROLE_" + user.getRole().name())
                .disabled(!accountActive)
                .build();
    }
}
