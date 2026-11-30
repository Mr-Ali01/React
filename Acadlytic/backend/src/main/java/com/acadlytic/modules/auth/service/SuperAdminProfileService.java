package com.acadlytic.modules.auth.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.dto.SuperAdminProfileResponse;
import com.acadlytic.modules.auth.dto.UpdateSuperAdminProfileRequest;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.security.SecurityContextService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class SuperAdminProfileService {

    private final UserRepository userRepository;
    private final SecurityContextService securityContextService;

    public SuperAdminProfileService(
            UserRepository userRepository,
            SecurityContextService securityContextService) {
        this.userRepository = userRepository;
        this.securityContextService = securityContextService;
    }

    public SuperAdminProfileResponse getOwnProfile() {
        User user = requireCurrentSuperAdmin();
        return toResponse(user);
    }

    @Transactional
    public SuperAdminProfileResponse updateOwnProfile(UpdateSuperAdminProfileRequest request) {
        User user = requireCurrentSuperAdmin();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        String phone = request.contactPhone() != null ? request.contactPhone().trim() : null;
        user.setContactPhone(phone != null && !phone.isEmpty() ? phone : null);
        User saved = userRepository.save(user);
        return toResponse(saved);
    }

    private User requireCurrentSuperAdmin() {
        Long userId = securityContextService.requireCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "Authenticated user not found", HttpStatus.NOT_FOUND));
        if (user.getRole() != Role.SUPER_ADMIN) {
            throw new AppException("FORBIDDEN", "Only SUPER_ADMIN can access this resource", HttpStatus.FORBIDDEN);
        }
        return user;
    }

    private SuperAdminProfileResponse toResponse(User user) {
        return new SuperAdminProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getContactPhone(),
                user.getRole(),
                user.getStatus(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
