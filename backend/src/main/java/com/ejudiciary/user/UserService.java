package com.ejudiciary.user;

import java.util.Comparator;
import java.util.List;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.common.exception.ConflictException;
import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.InvalidRequestException;
import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.domain.AdminProfile;
import com.ejudiciary.domain.ClerkProfile;
import com.ejudiciary.domain.JudgeProfile;
import com.ejudiciary.domain.LawyerProfile;
import com.ejudiciary.domain.LitigantProfile;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.AdminProfileRepository;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.ClerkProfileRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.JudgeProfileRepository;
import com.ejudiciary.domain.repository.LawyerProfileRepository;
import com.ejudiciary.domain.repository.LegalRepresentationRepository;
import com.ejudiciary.domain.repository.LitigantProfileRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.security.CurrentUser;
import com.ejudiciary.user.dto.ChangeRoleRequest;
import com.ejudiciary.user.dto.CreateUserRequest;
import com.ejudiciary.user.dto.ProfileFields;
import com.ejudiciary.user.dto.UpdateUserRequest;
import com.ejudiciary.user.dto.UserResponse;

/**
 * UC-12 Manage Users and Roles (ADMIN only).
 *
 * Decision D9 (OQ-5): changing a role never deletes the old profile row. The new role's profile row is created
 * only if the user has never held that role; otherwise the existing row is reused.
 */
@Service
@Transactional
public class UserService {

    static final int MIN_PASSWORD = 8;

    private final UserAccountRepository users;
    private final AdminProfileRepository adminProfiles;
    private final ClerkProfileRepository clerkProfiles;
    private final JudgeProfileRepository judgeProfiles;
    private final LawyerProfileRepository lawyerProfiles;
    private final LitigantProfileRepository litigantProfiles;
    private final JudgeAssignmentRepository judgeAssignments;
    private final LegalRepresentationRepository representations;
    private final CasePartyRepository parties;
    private final PasswordEncoder encoder;

    public UserService(UserAccountRepository users, AdminProfileRepository adminProfiles,
            ClerkProfileRepository clerkProfiles, JudgeProfileRepository judgeProfiles,
            LawyerProfileRepository lawyerProfiles, LitigantProfileRepository litigantProfiles,
            JudgeAssignmentRepository judgeAssignments, LegalRepresentationRepository representations,
            CasePartyRepository parties, PasswordEncoder encoder) {
        this.users = users;
        this.adminProfiles = adminProfiles;
        this.clerkProfiles = clerkProfiles;
        this.judgeProfiles = judgeProfiles;
        this.lawyerProfiles = lawyerProfiles;
        this.litigantProfiles = litigantProfiles;
        this.judgeAssignments = judgeAssignments;
        this.representations = representations;
        this.parties = parties;
        this.encoder = encoder;
    }

    // ------------------------------------------------------------------ list

    @Transactional(readOnly = true)
    public List<UserResponse> list(String roleName, CurrentUser caller) {
        requireAdmin(caller);
        List<UserAccount> found = (roleName == null || roleName.isBlank())
                ? users.findAll()
                : users.findByRole(parseRole(roleName));
        return found.stream().sorted(Comparator.comparing(UserAccount::getId)).map(UserResponse::of).toList();
    }

    // ---------------------------------------------------------------- create

    /** UC-12 main scenario: account row and profile row in one transaction. */
    public UserResponse create(CreateUserRequest request, CurrentUser caller) {
        requireAdmin(caller);
        Role role = parseRole(request.role());
        String username = request.username().trim();
        if (username.length() < 3 || username.chars().anyMatch(Character::isWhitespace)) {
            throw new InvalidRequestException("username must be 3 to 50 characters without spaces");
        }
        if (request.displayName().isBlank()) {
            throw new InvalidRequestException("displayName is required");
        }
        requirePasswordLength(request.password());
        checkNewProfile(role, request.profile());           // 422 first, then 409 on duplicate numbers
        if (users.existsByUsername(username)) {
            throw new ConflictException("Username '" + username + "' is already taken");
        }

        UserAccount user = new UserAccount();
        user.setUsername(username);
        user.setPasswordHash(encoder.encode(request.password()));
        user.setDisplayName(request.displayName().trim());
        user.setContactNo(blankToNull(request.contactNo()));
        user.setRole(role);
        user.setActive(true);
        user = users.saveAndFlush(user);

        saveProfile(user, role, request.profile());
        return UserResponse.of(user);
    }

    // ---------------------------------------------------------------- update

    /** UC-12 update: only the fields that are sent change. */
    public UserResponse update(Long id, UpdateUserRequest request, CurrentUser caller) {
        requireAdmin(caller);
        UserAccount user = find(id);

        if (request.displayName() != null && request.displayName().isBlank()) {
            throw new InvalidRequestException("displayName cannot be blank");
        }
        boolean resetPassword = request.password() != null && !request.password().isBlank();
        if (resetPassword) {
            requirePasswordLength(request.password());
        }
        updateProfile(user, request.profile());

        if (request.displayName() != null) {
            user.setDisplayName(request.displayName().trim());
        }
        if (request.contactNo() != null) {
            user.setContactNo(blankToNull(request.contactNo()));
        }
        if (resetPassword) {
            user.setPasswordHash(encoder.encode(request.password()));
        }
        return UserResponse.of(users.save(user));
    }

    // ----------------------------------------------------------- change role

    /** UC-12 assign role. The user's existing token stops working (JwtFilter compares the role). */
    public UserResponse changeRole(Long id, ChangeRoleRequest request, CurrentUser caller) {
        requireAdmin(caller);
        UserAccount user = find(id);
        Role newRole = parseRole(request.role());

        if (user.getId().equals(caller.userId())) {
            throw new ConflictException("You cannot change your own role");
        }
        if (user.getRole() == newRole) {
            throw new ConflictException("The user already has the role " + newRole);
        }
        requireNoCaseLinks(user);

        if (!hasProfile(user.getId(), newRole)) {
            checkNewProfile(newRole, request.profile());
            saveProfile(user, newRole, request.profile());
        }
        user.setRole(newRole);
        return UserResponse.of(users.save(user));
    }

    /** A judge with a current assignment, current counsel, or any party would break case scoping if the role changed. */
    private void requireNoCaseLinks(UserAccount user) {
        switch (user.getRole()) {
            case JUDGE -> {
                if (judgeAssignments.existsByJudgeIdAndEndedOnIsNull(user.getId())) {
                    throw new ConflictException("This judge is currently assigned to a case. Reassign the case first");
                }
            }
            case LAWYER -> {
                if (representations.existsByLawyerIdAndEndsOnIsNull(user.getId())) {
                    throw new ConflictException("This lawyer currently represents a party. Replace the counsel first");
                }
            }
            case LITIGANT -> {
                if (parties.existsByLitigantId(user.getId())) {
                    throw new ConflictException("This litigant is a party in a case and cannot change role");
                }
            }
            default -> {
                // ADMIN and CLERK have no case links
            }
        }
    }

    // ------------------------------------------------------------ deactivate

    /** UC-12 deactivate: idempotent. The token stops working at once because JwtFilter checks the database. */
    public UserResponse deactivate(Long id, CurrentUser caller) {
        requireAdmin(caller);
        UserAccount user = find(id);
        if (user.getId().equals(caller.userId())) {
            throw new ConflictException("You cannot deactivate your own account");
        }
        user.setActive(false);
        return UserResponse.of(users.save(user));
    }

    // -------------------------------------------------------------- profiles

    private boolean hasProfile(Long userId, Role role) {
        return switch (role) {
            case ADMIN -> adminProfiles.existsById(userId);
            case CLERK -> clerkProfiles.existsById(userId);
            case JUDGE -> judgeProfiles.existsById(userId);
            case LAWYER -> lawyerProfiles.existsById(userId);
            case LITIGANT -> litigantProfiles.existsById(userId);
        };
    }

    /** Required fields present (422) and numbers unused (409), for a profile that does not exist yet. */
    private void checkNewProfile(Role role, ProfileFields f) {
        switch (role) {
            case ADMIN -> {
                String v = need(f.adminId(), "adminId", role);
                if (adminProfiles.existsByAdminId(v)) {
                    throw duplicate("adminId", v);
                }
            }
            case CLERK -> {
                String v = need(f.employeeId(), "employeeId", role);
                if (clerkProfiles.existsByEmployeeId(v)) {
                    throw duplicate("employeeId", v);
                }
            }
            case JUDGE -> {
                String v = need(f.judgeNumber(), "judgeNumber", role);
                if (judgeProfiles.existsByJudgeNumber(v)) {
                    throw duplicate("judgeNumber", v);
                }
            }
            case LAWYER -> {
                String v = need(f.barNumber(), "barNumber", role);
                if (lawyerProfiles.existsByBarNumber(v)) {
                    throw duplicate("barNumber", v);
                }
            }
            case LITIGANT -> {
                String number = need(f.litigantNumber(), "litigantNumber", role);
                String nid = need(f.nationalId(), "nationalId", role);
                if (litigantProfiles.existsByLitigantNumber(number)) {
                    throw duplicate("litigantNumber", number);
                }
                if (litigantProfiles.existsByNationalId(nid)) {
                    throw duplicate("nationalId", nid);
                }
            }
        }
    }

    /** Call only after checkNewProfile. */
    private void saveProfile(UserAccount user, Role role, ProfileFields f) {
        Long id = user.getId();
        switch (role) {
            case ADMIN -> {
                AdminProfile p = new AdminProfile();
                p.setUserId(id);
                p.setAdminId(f.adminId().trim());
                adminProfiles.save(p);
            }
            case CLERK -> {
                ClerkProfile p = new ClerkProfile();
                p.setUserId(id);
                p.setEmployeeId(f.employeeId().trim());
                clerkProfiles.save(p);
            }
            case JUDGE -> {
                JudgeProfile p = new JudgeProfile();
                p.setUserId(id);
                p.setJudgeNumber(f.judgeNumber().trim());
                p.setDesignation(blankToNull(f.designation()));
                p.setCourtroomNo(blankToNull(f.courtroomNo()));
                judgeProfiles.save(p);
            }
            case LAWYER -> {
                LawyerProfile p = new LawyerProfile();
                p.setUserId(id);
                p.setBarNumber(f.barNumber().trim());
                p.setContactNumber(user.getContactNo());
                p.setChamberAddress(blankToNull(f.chamberAddress()));
                lawyerProfiles.save(p);
            }
            case LITIGANT -> {
                LitigantProfile p = new LitigantProfile();
                p.setUserId(id);
                p.setLitigantNumber(f.litigantNumber().trim());
                p.setNationalId(f.nationalId().trim());
                p.setAddress(blankToNull(f.address()));
                litigantProfiles.save(p);
            }
        }
    }

    /** PUT: change only the profile fields that were sent, for the user's current role. Other roles' fields are ignored. */
    private void updateProfile(UserAccount user, ProfileFields f) {
        Role role = user.getRole();
        Long id = user.getId();
        switch (role) {
            case ADMIN -> {
                AdminProfile p = adminProfiles.findById(id).orElse(null);
                if (p == null) {
                    createMissingIfSent(user, f, f.adminId() != null);
                } else if (f.adminId() != null) {
                    String v = need(f.adminId(), "adminId", role);
                    if (!v.equals(p.getAdminId())) {
                        if (adminProfiles.existsByAdminId(v)) {
                            throw duplicate("adminId", v);
                        }
                        p.setAdminId(v);
                    }
                }
            }
            case CLERK -> {
                ClerkProfile p = clerkProfiles.findById(id).orElse(null);
                if (p == null) {
                    createMissingIfSent(user, f, f.employeeId() != null);
                } else if (f.employeeId() != null) {
                    String v = need(f.employeeId(), "employeeId", role);
                    if (!v.equals(p.getEmployeeId())) {
                        if (clerkProfiles.existsByEmployeeId(v)) {
                            throw duplicate("employeeId", v);
                        }
                        p.setEmployeeId(v);
                    }
                }
            }
            case JUDGE -> {
                JudgeProfile p = judgeProfiles.findById(id).orElse(null);
                if (p == null) {
                    createMissingIfSent(user, f, f.judgeNumber() != null || f.designation() != null
                            || f.courtroomNo() != null);
                    return;
                }
                if (f.judgeNumber() != null) {
                    String v = need(f.judgeNumber(), "judgeNumber", role);
                    if (!v.equals(p.getJudgeNumber())) {
                        if (judgeProfiles.existsByJudgeNumber(v)) {
                            throw duplicate("judgeNumber", v);
                        }
                        p.setJudgeNumber(v);
                    }
                }
                if (f.designation() != null) {
                    p.setDesignation(blankToNull(f.designation()));
                }
                if (f.courtroomNo() != null) {
                    p.setCourtroomNo(blankToNull(f.courtroomNo()));
                }
            }
            case LAWYER -> {
                LawyerProfile p = lawyerProfiles.findById(id).orElse(null);
                if (p == null) {
                    createMissingIfSent(user, f, f.barNumber() != null || f.chamberAddress() != null);
                    return;
                }
                if (f.barNumber() != null) {
                    String v = need(f.barNumber(), "barNumber", role);
                    if (!v.equals(p.getBarNumber())) {
                        if (lawyerProfiles.existsByBarNumber(v)) {
                            throw duplicate("barNumber", v);
                        }
                        p.setBarNumber(v);
                    }
                }
                if (f.chamberAddress() != null) {
                    p.setChamberAddress(blankToNull(f.chamberAddress()));
                }
            }
            case LITIGANT -> {
                LitigantProfile p = litigantProfiles.findById(id).orElse(null);
                if (p == null) {
                    createMissingIfSent(user, f, f.litigantNumber() != null || f.nationalId() != null
                            || f.address() != null);
                    return;
                }
                if (f.litigantNumber() != null) {
                    String v = need(f.litigantNumber(), "litigantNumber", role);
                    if (!v.equals(p.getLitigantNumber())) {
                        if (litigantProfiles.existsByLitigantNumber(v)) {
                            throw duplicate("litigantNumber", v);
                        }
                        p.setLitigantNumber(v);
                    }
                }
                if (f.nationalId() != null) {
                    String v = need(f.nationalId(), "nationalId", role);
                    if (!v.equals(p.getNationalId())) {
                        if (litigantProfiles.existsByNationalId(v)) {
                            throw duplicate("nationalId", v);
                        }
                        p.setNationalId(v);
                    }
                }
                if (f.address() != null) {
                    p.setAddress(blankToNull(f.address()));
                }
            }
        }
    }

    /** A user without a profile row (should not happen) gets one when the admin sends profile fields. */
    private void createMissingIfSent(UserAccount user, ProfileFields f, boolean anySent) {
        if (anySent) {
            checkNewProfile(user.getRole(), f);
            saveProfile(user, user.getRole(), f);
        }
    }

    // ---------------------------------------------------------------- helpers

    private UserAccount find(Long id) {
        return users.findById(id).orElseThrow(() -> new NotFoundException("User not found"));
    }

    private static Role parseRole(String name) {
        if (name == null || name.isBlank()) {
            throw new InvalidRequestException("role is required");
        }
        try {
            return Role.valueOf(name.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("Unknown role '" + name + "'. Use ADMIN, CLERK, JUDGE, LAWYER or LITIGANT");
        }
    }

    private static String need(String value, String field, Role role) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(field + " is required for the role " + role);
        }
        return value.trim();
    }

    private static void requirePasswordLength(String password) {
        if (password.length() < MIN_PASSWORD) {
            throw new InvalidRequestException("password must be at least " + MIN_PASSWORD + " characters");
        }
    }

    private static ConflictException duplicate(String field, String value) {
        return new ConflictException(field + " '" + value + "' is already in use");
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static void requireAdmin(CurrentUser user) {
        if (user.role() != Role.ADMIN) {
            throw new ForbiddenException("Only an administrator can manage users");
        }
    }
}
