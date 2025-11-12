package com.example.XDMHPL_Back_end.Services;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

import java.util.Optional;
import java.util.Date;
import java.util.List;
import java.util.ArrayList;

import com.example.XDMHPL_Back_end.Repositories.*;
import com.example.XDMHPL_Back_end.model.*;
import com.example.XDMHPL_Back_end.DTO.NotificationDTO;

@ExtendWith(MockitoExtension.class)
class FriendServiceTest {
    @Mock
    private UserRepository userRepository;

    @Mock
    private FriendRepository friendRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private NotificationRepository notificationRepository;

    @InjectMocks
    private FriendService friendService;

    private Users sender;
    private Users receiver;
    private Users admin;
    private Friend friendRequest;

    @BeforeEach
    void setUp() {
        sender = new Users();
        sender.setUserID(1);
        sender.setRole("user");
        sender.setUserName("sender_user");
        sender.setFriendOf(new ArrayList<>());
        sender.setFriends(new ArrayList<>());

        receiver = new Users();
        receiver.setUserID(2);
        receiver.setRole("user");
        receiver.setUserName("receiver_user");
        receiver.setFriendOf(new ArrayList<>());
        receiver.setFriends(new ArrayList<>());

        admin = new Users();
        admin.setUserID(3);
        admin.setRole("admin");
        admin.setUserName("admin_user");

        friendRequest = new Friend();
        friendRequest.setFriendID(1);
        friendRequest.setUser(sender);
        friendRequest.setFriendUser(receiver);
        friendRequest.setStatus(FriendStatus.PENDING);
        friendRequest.setCreatedAt(new Date());
    }

    @AfterEach
    void tearDown() {
        sender = null;
        receiver = null;
        admin = null;
        friendRequest = null;
    }

    // ==================== getUserOnline Tests ====================

    @Test
    void getUserOnline_ShouldReturnAllUsersExceptCurrentAndAdmin() {
        // Arrange
        Users user1 = new Users();
        user1.setUserID(4);
        user1.setRole("user");

        Users user2 = new Users();
        user2.setUserID(5);
        user2.setRole("user");

        List<Users> users = List.of(user2, user1);

        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findAllByUserIDNotAndRoleNot(1, "admin")).thenReturn(users);

        // Act
        List<Users> result = friendService.getUserOnline(1);

        // Assert
        assertNotNull(result);
        assertEquals(2, result.size());
        assertFalse(result.stream().anyMatch(u -> u.getUserID() == 1)); // không chứa user hiện tại
        assertFalse(result.stream().anyMatch(u -> "admin".equals(u.getRole()))); // không chứa admin
        verify(userRepository, times(1)).findById(1);
        verify(userRepository, times(1)).findAllByUserIDNotAndRoleNot(1, "admin");
    }

    @Test
    void getUserOnline_ShouldThrowException_WhenUserNotFound() {
        // Arrange
        when(userRepository.findById(999)).thenReturn(Optional.empty());

        // Act & Assert
        assertThrows(UsernameNotFoundException.class, () -> {
            friendService.getUserOnline(999);
        });
        verify(userRepository, times(1)).findById(999);
        verify(userRepository, never()).findAllByUserIDNotAndRoleNot(anyInt(), anyString());
    }

    @Test
    void getUserOnline_ShouldReturnEmptyList_WhenNoOtherUsers() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findAllByUserIDNotAndRoleNot(1, "admin")).thenReturn(new ArrayList<>());

        // Act
        List<Users> result = friendService.getUserOnline(1);

        // Assert
        assertNotNull(result);
        assertTrue(result.isEmpty());
        verify(userRepository, times(1)).findById(1);
    }

    // ==================== sentFriendRequest Tests ====================

    @Test
    void sentFriendRequest_ShouldCreateFriendRequestAndNotification_Successfully() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.of(receiver));
        when(friendRepository.save(any(Friend.class))).thenReturn(friendRequest);

        NotificationDTO notification = new NotificationDTO();
        notification.setContent("Đã gửi lời mời kết bạn");
        when(notificationService.createNotification(
                eq(2), eq(1), eq(NotificationStatus.FRIEND_REQUEST),
                isNull(), isNull(), isNull(), eq("Đã gửi lời mời kết bạn")))
                .thenReturn(notification);

        // Act
        NotificationDTO result = friendService.sentFriendRequest(1, 2);

        // Assert
        assertNotNull(result);
        assertEquals("Đã gửi lời mời kết bạn", result.getContent());
        verify(userRepository, times(1)).findById(1);
        verify(userRepository, times(1)).findById(2);
        verify(friendRepository, times(1)).save(any(Friend.class));
        verify(notificationService, times(1)).createNotification(
                eq(2), eq(1), eq(NotificationStatus.FRIEND_REQUEST),
                isNull(), isNull(), isNull(), eq("Đã gửi lời mời kết bạn"));
    }

    @Test
    void sentFriendRequest_ShouldThrowException_WhenSenderNotFound() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            friendService.sentFriendRequest(1, 2);
        });
        assertTrue(exception.getMessage().contains("Không tìm thấy bài đăng với ID: 1"));
        verify(friendRepository, never()).save(any(Friend.class));
        verify(notificationService, never()).createNotification(anyInt(), anyInt(), any(), any(), any(), any(), anyString());
    }

    @Test
    void sentFriendRequest_ShouldThrowException_WhenReceiverNotFound() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            friendService.sentFriendRequest(1, 2);
        });
        assertTrue(exception.getMessage().contains("Không tìm thấy người dùng với ID: 2"));
        verify(friendRepository, never()).save(any(Friend.class));
    }

    // ==================== deleteFriend Tests ====================

    @Test
    void deleteFriend_ShouldDeleteFriendship_WhenFoundInNormalDirection() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.of(receiver));
        when(friendRepository.findByUserAndFriendUser(sender, receiver))
                .thenReturn(Optional.of(friendRequest));
        doNothing().when(notificationRepository).deleteByUser_UserIDAndSender_UserIDAndType(
                2, 1, NotificationStatus.FRIEND_REQUEST);
        doNothing().when(friendRepository).delete(friendRequest);

        // Act
        friendService.deleteFriend(1, 2);

        // Assert
        verify(userRepository, times(1)).findById(1);
        verify(userRepository, times(1)).findById(2);
        verify(friendRepository, times(1)).findByUserAndFriendUser(sender, receiver);
        verify(notificationRepository, times(1)).deleteByUser_UserIDAndSender_UserIDAndType(
                2, 1, NotificationStatus.FRIEND_REQUEST);
        verify(friendRepository, times(1)).delete(friendRequest);
    }

    @Test
    void deleteFriend_ShouldDeleteFriendship_WhenFoundInReverseDirection() {
        // Arrange
        Friend reverseFriend = new Friend();
        reverseFriend.setUser(receiver);
        reverseFriend.setFriendUser(sender);
        reverseFriend.setStatus(FriendStatus.ACCEPTED);

        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.of(receiver));
        when(friendRepository.findByUserAndFriendUser(sender, receiver))
                .thenReturn(Optional.empty());
        when(friendRepository.findByUserAndFriendUser(receiver, sender))
                .thenReturn(Optional.of(reverseFriend));
        doNothing().when(notificationRepository).deleteByUser_UserIDAndSender_UserIDAndType(
                1, 2, NotificationStatus.FRIEND_REQUEST);
        doNothing().when(friendRepository).delete(reverseFriend);

        // Act
        friendService.deleteFriend(1, 2);

        // Assert
        verify(friendRepository, times(1)).findByUserAndFriendUser(sender, receiver);
        verify(friendRepository, times(1)).findByUserAndFriendUser(receiver, sender);
        verify(notificationRepository, times(1)).deleteByUser_UserIDAndSender_UserIDAndType(
                1, 2, NotificationStatus.FRIEND_REQUEST);
        verify(friendRepository, times(1)).delete(reverseFriend);
    }

    @Test
    void deleteFriend_ShouldThrowException_WhenFriendshipNotFound() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.of(receiver));
        when(friendRepository.findByUserAndFriendUser(sender, receiver))
                .thenReturn(Optional.empty());
        when(friendRepository.findByUserAndFriendUser(receiver, sender))
                .thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            friendService.deleteFriend(1, 2);
        });
        assertTrue(exception.getMessage().contains("Không tìm thấy mối quan hệ bạn bè giữa hai người dùng"));
        verify(friendRepository, never()).delete(any(Friend.class));
    }

    @Test
    void deleteFriend_ShouldThrowException_WhenSenderNotFound() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            friendService.deleteFriend(1, 2);
        });
        assertTrue(exception.getMessage().contains("Không tìm thấy người dùng với ID: 1"));
        verify(friendRepository, never()).delete(any(Friend.class));
    }

    // ==================== acceptFriend Tests ====================

    @Test
    void acceptFriend_ShouldUpdateStatusToAccepted_Successfully() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.of(receiver));
        when(friendRepository.findByUserAndFriendUser(sender, receiver))
                .thenReturn(Optional.of(friendRequest));
        when(friendRepository.save(any(Friend.class))).thenReturn(friendRequest);

        // Act
        friendService.acceptFriend(1, 2);

        // Assert
        assertEquals(FriendStatus.ACCEPTED, friendRequest.getStatus());
        verify(userRepository, times(1)).findById(1);
        verify(userRepository, times(1)).findById(2);
        verify(friendRepository, times(1)).findByUserAndFriendUser(sender, receiver);
        verify(friendRepository, times(1)).save(friendRequest);
    }

    @Test
    void acceptFriend_ShouldThrowException_WhenFriendRequestNotFound() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.of(receiver));
        when(friendRepository.findByUserAndFriendUser(sender, receiver))
                .thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            friendService.acceptFriend(1, 2);
        });
        assertTrue(exception.getMessage().contains("Không tìm thấy yêu cầu kết bạn giữa hai người dùng"));
        verify(friendRepository, never()).save(any(Friend.class));
    }

    @Test
    void acceptFriend_ShouldThrowException_WhenReceiverNotFound() {
        // Arrange
        when(userRepository.findById(1)).thenReturn(Optional.of(sender));
        when(userRepository.findById(2)).thenReturn(Optional.empty());

        // Act & Assert
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> {
            friendService.acceptFriend(1, 2);
        });
        assertTrue(exception.getMessage().contains("Không tìm thấy người dùng với ID: 2"));
        verify(friendRepository, never()).save(any(Friend.class));
    }

    // ==================== getFriendStatus Tests ====================

    @Test
    void getFriendStatus_ShouldReturn_BanBe_WhenStatusIsAccepted() {
        // Arrange
        friendRequest.setStatus(FriendStatus.ACCEPTED);
        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(1, 2))
                .thenReturn(Optional.of(friendRequest));

        // Act
        String result = friendService.getFriendStatus(1, 2);

        // Assert
        assertEquals("bạn bè", result);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(1, 2);
    }

    @Test
    void getFriendStatus_ShouldReturn_DangCho_WhenStatusIsPending() {
        // Arrange
        friendRequest.setStatus(FriendStatus.PENDING);
        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(1, 2))
                .thenReturn(Optional.of(friendRequest));

        // Act
        String result = friendService.getFriendStatus(1, 2);

        // Assert
        assertEquals("đang chờ", result);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(1, 2);
    }

    @Test
    void getFriendStatus_ShouldReturn_ChoXacNhan_WhenReverseRequestIsPending() {
        // Arrange
        Friend reverseFriend = new Friend();
        reverseFriend.setUser(receiver);
        reverseFriend.setFriendUser(sender);
        reverseFriend.setStatus(FriendStatus.PENDING);

        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(1, 2))
                .thenReturn(Optional.empty());
        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(2, 1))
                .thenReturn(Optional.of(reverseFriend));

        // Act
        String result = friendService.getFriendStatus(1, 2);

        // Assert
        assertEquals("chờ xác nhận", result);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(1, 2);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(2, 1);
    }

    @Test
    void getFriendStatus_ShouldReturn_BanBe_WhenReverseRequestIsAccepted() {
        // Arrange
        Friend reverseFriend = new Friend();
        reverseFriend.setUser(receiver);
        reverseFriend.setFriendUser(sender);
        reverseFriend.setStatus(FriendStatus.ACCEPTED);

        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(1, 2))
                .thenReturn(Optional.empty());
        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(2, 1))
                .thenReturn(Optional.of(reverseFriend));

        // Act
        String result = friendService.getFriendStatus(1, 2);

        // Assert
        assertEquals("bạn bè", result);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(1, 2);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(2, 1);
    }

    @Test
    void getFriendStatus_ShouldReturn_KetBan_WhenNoRelationshipExists() {
        // Arrange
        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(1, 2))
                .thenReturn(Optional.empty());
        when(friendRepository.findByUser_UserIDAndFriendUser_UserID(2, 1))
                .thenReturn(Optional.empty());

        // Act
        String result = friendService.getFriendStatus(1, 2);

        // Assert
        assertEquals("kết bạn", result);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(1, 2);
        verify(friendRepository, times(1)).findByUser_UserIDAndFriendUser_UserID(2, 1);
    }
}