package com.shreyansh.hostelfinderbackend.config;

import com.shreyansh.hostelfinderbackend.entity.Role;
import com.shreyansh.hostelfinderbackend.entity.User;
import com.shreyansh.hostelfinderbackend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminSeederTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AdminSeeder seeder;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(seeder, "adminFullName", "Platform Admin");
    }

    private void configure(String email, String password) {
        ReflectionTestUtils.setField(seeder, "adminEmail", email);
        ReflectionTestUtils.setField(seeder, "adminPassword", password);
    }

    @Test
    void run_doesNothingWhenNotConfigured() {
        configure("", "");

        seeder.run(null);

        verifyNoInteractions(userRepository);
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void run_createsAdminWithEncodedPassword() {
        configure("admin@example.com", "a-long-password");
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("a-long-password")).thenReturn("encoded-hash");

        seeder.run(null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("admin@example.com", saved.getEmail());
        assertEquals(Role.ADMIN, saved.getRole());
        assertEquals("encoded-hash", saved.getPassword());
        assertNotEquals("a-long-password", saved.getPassword());
    }

    @Test
    void run_skipsWhenAccountAlreadyExists() {
        configure("admin@example.com", "a-long-password");
        User existing = new User(1L, "Existing", "admin@example.com", "hash", Role.ADMIN);
        when(userRepository.findByEmail("admin@example.com")).thenReturn(Optional.of(existing));

        seeder.run(null);

        verify(userRepository, never()).save(any(User.class));
        verifyNoInteractions(passwordEncoder);
    }

    @Test
    void run_failsFastOnShortPassword() {
        configure("admin@example.com", "short");

        assertThrows(IllegalStateException.class, () -> seeder.run(null));

        verify(userRepository, never()).save(any(User.class));
    }
}
