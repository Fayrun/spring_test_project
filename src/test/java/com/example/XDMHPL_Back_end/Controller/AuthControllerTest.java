package com.example.XDMHPL_Back_end.Controller;

import com.example.XDMHPL_Back_end.DTO.LoginRequest;
import com.example.XDMHPL_Back_end.Repositories.SessionRepository;
import com.example.XDMHPL_Back_end.Repositories.UserRepository;
import com.example.XDMHPL_Back_end.model.Session;
import com.example.XDMHPL_Back_end.model.Users;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private SessionRepository sessionRepository;

    @Autowired
    private Users testUser;
    @Mock
    private PasswordEncoder passwordEncoder;
    @BeforeEach
    void setUp() {
        // Xóa dữ liệu cũ
        when(passwordEncoder.encode(anyString())).thenReturn("encoded_password");
        sessionRepository.deleteAll();
        userRepository.deleteAll();

        // Tạo user test trong database
        testUser = new Users();
        testUser.setUserName("testuser");
        testUser.setEmail("test@example.com");
        testUser.setPhoneNumber("0123456789");
        testUser.setPassword(passwordEncoder.encode("password123"));
        testUser.setRole("USER");
        testUser.setFullName("Test User");
        testUser = userRepository.save(testUser);
    }

    @AfterEach
    void tearDown() {
        // Cleanup sau mỗi test
        sessionRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void login_WithValidCredentials_ShouldReturnSessionId() throws Exception {
        // Arrange
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUserIdentifier("testuser");
        loginRequest.setPassword("password123");
        loginRequest.setRole("USER");
        loginRequest.setDeviceInfo("Mozilla/5.0");

        // Act & Assert
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").isNotEmpty())
                .andExpect(jsonPath("$.user.userName").value("testuser"))
                .andExpect(jsonPath("$.user.email").value("test@example.com"))
                .andExpect(jsonPath("$.message").value(containsString("thành công")));

        // Verify: Kiểm tra session đã được tạo trong database
        var sessions = sessionRepository.findByUser(testUser);
        assertEquals(1, sessions.size());
        assertEquals("Mozilla/5.0", sessions.get(0).getDeviceInfo());
    }

    @Test
    void login_WithInvalidPassword_ShouldReturnUnauthorized() throws Exception {
        // Arrange
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUserIdentifier("testuser");
        loginRequest.setPassword("wrongpassword");
        loginRequest.setRole("USER");

        // Act & Assert
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(containsString("không chính xác")));
    }

    @Test
    void login_WithWrongRole_ShouldReturnForbidden() throws Exception {
        // Arrange
        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUserIdentifier("testuser");
        loginRequest.setPassword("password123");
        loginRequest.setRole("ADMIN"); // User có role USER nhưng đăng nhập với ADMIN

        // Act & Assert
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value(containsString("không có quyền")));
    }

    @Test
    void login_WithExistingSession_ShouldReturnExistingSession() throws Exception {
        // Arrange: Tạo session có sẵn
        Session existingSession = new Session();
        existingSession.setUser(testUser);
        existingSession.setSessionID("existing-session-id");
        existingSession.setDeviceInfo("Mozilla/5.0");
        existingSession.setCreatedAt(LocalDateTime.now());
        existingSession.setExpiresAt(LocalDateTime.now().plusHours(1));
        sessionRepository.save(existingSession);

        LoginRequest loginRequest = new LoginRequest();
        loginRequest.setUserIdentifier("testuser");
        loginRequest.setPassword("password123");
        loginRequest.setRole("USER");
        loginRequest.setDeviceInfo("Mozilla/5.0");

        // Act & Assert
        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginRequest)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value("existing-session-id"))
                .andExpect(jsonPath("$.message").value(containsString("session hiện tại")));

        // Verify: Không tạo session mới
        var sessions = sessionRepository.findByUser(testUser);
        assertEquals(1, sessions.size());
    }

    @Test
    void checkUserSession_WithActiveSession_ShouldReturnOk() throws Exception {
        // Arrange: Tạo active session
        Session activeSession = new Session();
        activeSession.setUser(testUser);
        activeSession.setSessionID("test-session-id");
        activeSession.setDeviceInfo("Chrome");
        activeSession.setCreatedAt(LocalDateTime.now());
        activeSession.setExpiresAt(LocalDateTime.now().plusHours(1));
        sessionRepository.save(activeSession);

        // Act & Assert
        mockMvc.perform(get("/auth/check-session/" + testUser.getUserID()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.error").value(containsString("đang hoạt động")));
    }

    @Test
    void checkUserSession_WithoutActiveSession_ShouldReturnNotFound() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/auth/check-session/" + testUser.getUserID()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value(containsString("không có session")));
    }

    @Test
    void logout_WithValidSessionId_ShouldDeleteSession() throws Exception {
        // Arrange: Tạo session
        Session session = new Session();
        session.setUser(testUser);
        session.setSessionID("logout-test-session");
        session.setDeviceInfo("Safari");
        session.setCreatedAt(LocalDateTime.now());
        session.setExpiresAt(LocalDateTime.now().plusHours(1));
        sessionRepository.save(session);

        // Act & Assert
        mockMvc.perform(post("/auth/logout")
                        .header("SessionID", "logout-test-session"))
                .andExpect(status().isOk());

        // Verify: Session đã bị xóa
        var sessions = sessionRepository.findByUser(testUser);
        assertTrue(sessions.isEmpty());
    }

    @Test
    void getCurrentUser_WithValidUserId_ShouldReturnUserInfo() throws Exception {
        // Act & Assert
        mockMvc.perform(get("/auth/current-user/" + testUser.getUserID()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userName").value("testuser"))
                .andExpect(jsonPath("$.email").value("test@example.com"));
    }

    @Test
    void forgotPassword_WithValidEmail_ShouldReturnSuccessMessage() throws Exception {
        // Arrange
        Map<String, String> request = new HashMap<>();
        request.put("email", "test@example.com");

        // Act & Assert
        mockMvc.perform(post("/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("Link đặt lại mật khẩu")));
    }

    @Test
    void resetPassword_WithValidToken_ShouldUpdatePassword() throws Exception {
        // Arrange
        String resetToken = "valid-reset-token";
        Map<String, String> request = new HashMap<>();
        request.put("password", "newPassword123");

        // Act & Assert
        mockMvc.perform(post("/auth/reset-password/" + resetToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value(containsString("thành công")));
    }
}