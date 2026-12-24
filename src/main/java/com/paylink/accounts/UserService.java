package com.paylink.accounts;

import java.time.Clock;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.paylink.accounts.dto.LoginRequest;
import com.paylink.accounts.dto.LoginResponse;
import com.paylink.accounts.dto.RegisterRequest;
import com.paylink.audit.AuditService;
import com.paylink.common.exception.DuplicateResourceException;
import com.paylink.common.exception.ResourceNotFoundException;
import com.paylink.security.JwtService;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final WalletRepository walletRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final Clock clock;

    public UserService(UserRepository userRepository, WalletRepository walletRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService,
                       AuditService auditService, Clock clock) {
        this.userRepository = userRepository;
        this.walletRepository = walletRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.clock = clock;
    }

    @Transactional
    public User registerCustomer(RegisterRequest request) {
        return createUser(request, UserRole.CUSTOMER);
    }

    @Transactional
    public User createStaff(RegisterRequest request, UserRole role, String admin) {
        if (role == UserRole.CUSTOMER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Customers register themselves");
        }
        User user = createUser(request, role);
        auditService.recordAction(admin, "STAFF_CREATED", "USER", String.valueOf(user.getUserId()), "Role " + role);
        return user;
    }

    private User createUser(RegisterRequest request, UserRole role) {
        String email = normalize(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email already exists!");
        }
        User user = userRepository.save(new User(request.fullName().trim(), email, request.phone(),
                passwordEncoder.encode(request.password()), role, clock.instant()));

        if (role == UserRole.CUSTOMER || role == UserRole.AGENT) {
            walletRepository.save(new Wallet(user.getUserId(), clock.instant()));
        }
        return user;
    }

    public LoginResponse loginUser(LoginRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));

        return new LoginResponse(user.getUserId(), user.getFullName(), user.getEmail(),
                user.getRole().name(), "Login successful", jwtService.generateToken(user));
    }

    /** Raises the customer's limits (FR-2). */
    @Transactional
    public User verifyCustomer(Long userId, String admin) {
        User user = getById(userId);
        user.verify();
        auditService.recordAction(admin, "CUSTOMER_VERIFIED", "USER", String.valueOf(userId), "Identity verified");
        return userRepository.save(user);
    }

    public User getById(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public User getByEmail(String email) {
        return userRepository.findByEmail(normalize(email))
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    public User getCustomerByEmail(String email) {
        User user = getByEmail(email);
        if (user.getRole() != UserRole.CUSTOMER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The selected user is not a customer");
        }
        return user;
    }

    private static String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
