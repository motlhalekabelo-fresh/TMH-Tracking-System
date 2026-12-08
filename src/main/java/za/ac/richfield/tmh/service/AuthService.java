package za.ac.richfield.tmh.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import za.ac.richfield.tmh.dao.DriverDao;
import za.ac.richfield.tmh.dao.UserDao;
import za.ac.richfield.tmh.dto.LoginRequest;
import za.ac.richfield.tmh.dto.LoginResponse;
import za.ac.richfield.tmh.exception.AuthenticationFailedException;
import za.ac.richfield.tmh.model.Driver;
import za.ac.richfield.tmh.model.User;
import za.ac.richfield.tmh.security.JwtUtil;

@Service
public class AuthService {
    private final UserDao userDao;
    private final DriverDao driverDao;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public AuthService(UserDao userDao, DriverDao driverDao, PasswordEncoder passwordEncoder, JwtUtil jwtUtil) {
        this.userDao = userDao;
        this.driverDao = driverDao;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
    }

    public LoginResponse login(LoginRequest request) {
        User user = userDao.findByUsername(request.username())
                .orElseThrow(() -> new AuthenticationFailedException("Invalid username or password."));

        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new AuthenticationFailedException("Invalid username or password.");
        }

        String displayName = "Fleet Administrator";
        if (user.getDriverId() != null) {
            Driver driver = driverDao.findById(user.getDriverId())
                    .orElseThrow(() -> new AuthenticationFailedException("Driver profile not found."));
            if (!"ACTIVE".equalsIgnoreCase(driver.getAccountStatus())) {
                throw new AuthenticationFailedException("Account deactivated. Contact fleet administration.");
            }
            displayName = driver.getFullName();
        }

        String token = jwtUtil.generateToken(user.getUserId(), user.getDriverId(), user.getUsername(), user.getRole());
        return new LoginResponse(token, user.getUserId(), user.getDriverId(), user.getUsername(), displayName, user.getRole());
    }
}
