package com.acadlytic.modules.auth.service;

import com.acadlytic.common.exception.AppException;
import com.acadlytic.modules.auth.dto.CollegeAccountProfileResponse;
import com.acadlytic.modules.auth.dto.UpdateCollegeAccountProfileRequest;
import com.acadlytic.modules.auth.entity.Role;
import com.acadlytic.modules.auth.entity.User;
import com.acadlytic.modules.auth.entity.UserStatus;
import com.acadlytic.modules.auth.repository.UserRepository;
import com.acadlytic.modules.colleges.entity.College;
import com.acadlytic.modules.colleges.entity.CollegeStatus;
import com.acadlytic.modules.colleges.repository.CollegeRepository;
import com.acadlytic.security.SecurityContextService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Self-service personal account profile service for eligible COLLEGE_ADMIN users (UI-03).
 * Strictly separated from institutional college profile and registration data.
 */
@Service
@Transactional(readOnly = true)
public class CollegeAccountProfileService {

    private final UserRepository userRepository;
    private final CollegeRepository collegeRepository;
    private final SecurityContextService securityContextService;

    public CollegeAccountProfileService(
            UserRepository userRepository,
            CollegeRepository collegeRepository,
            SecurityContextService securityContextService) {
        this.userRepository = userRepository;
        this.collegeRepository = collegeRepository;
        this.securityContextService = securityContextService;
    }

    public CollegeAccountProfileResponse getOwnAccountProfile() {
        UserAndCollege ctx = requireEligibleCollegeAdmin();
        return toResponse(ctx.user(), ctx.college());
    }

    @Transactional
    public CollegeAccountProfileResponse updateOwnAccountProfile(UpdateCollegeAccountProfileRequest request) {
        UserAndCollege ctx = requireEligibleCollegeAdmin();
        User user = ctx.user();
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        String phone = request.contactPhone() != null ? request.contactPhone().trim() : null;
        user.setContactPhone(phone != null && !phone.isEmpty() ? phone : null);
        User saved = userRepository.save(user);
        return toResponse(saved, ctx.college());
    }

    private UserAndCollege requireEligibleCollegeAdmin() {
        Long userId = securityContextService.requireCurrentUserId();
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new AppException("USER_NOT_FOUND", "Authenticated user not found", HttpStatus.NOT_FOUND));

        if (user.getRole() != Role.COLLEGE_OWNER && user.getRole() != Role.COLLEGE_ADMIN) {
            throw new AppException("FORBIDDEN", "Only COLLEGE_OWNER or COLLEGE_ADMIN can access this resource", HttpStatus.FORBIDDEN);
        }
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new AppException("AUTH_ACCOUNT_INACTIVE", "Account is not active", HttpStatus.FORBIDDEN);
        }
        if (user.getCollegeId() == null) {
            throw new AppException("COLLEGE_INACTIVE", "No college tenant associated with account", HttpStatus.FORBIDDEN);
        }

        College college = collegeRepository.findById(user.getCollegeId())
                .orElseThrow(() -> new AppException("COLLEGE_INACTIVE", "Associated college not found", HttpStatus.FORBIDDEN));

        if (college.isPermanentlyRejected() || college.getArchivedAt() != null) {
            throw new AppException("REGISTRATION_PERMANENTLY_REJECTED", "College registration is permanently rejected", HttpStatus.FORBIDDEN);
        }
        if (college.getStatus() == CollegeStatus.SUSPENDED) {
            throw new AppException("COLLEGE_SUSPENDED", "College account is suspended", HttpStatus.FORBIDDEN);
        }
        if (college.getStatus() == CollegeStatus.INACTIVE) {
            throw new AppException("COLLEGE_INACTIVE", "College account is inactive", HttpStatus.FORBIDDEN);
        }

        return new UserAndCollege(user, college);
    }

    private CollegeAccountProfileResponse toResponse(User user, College college) {
        return new CollegeAccountProfileResponse(
                user.getId(),
                user.getEmail(),
                user.getFirstName(),
                user.getLastName(),
                user.getContactPhone(),
                user.getRole(),
                user.getStatus(),
                user.getEmailVerifiedAt() != null,
                college.getId(),
                college.getName(),
                college.getCode(),
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }

    private record UserAndCollege(User user, College college) {}
}
