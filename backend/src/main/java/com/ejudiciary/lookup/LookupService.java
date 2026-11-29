package com.ejudiciary.lookup;

import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.domain.JudgeProfile;
import com.ejudiciary.domain.LawyerProfile;
import com.ejudiciary.domain.LitigantProfile;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.JudgeProfileRepository;
import com.ejudiciary.domain.repository.LawyerProfileRepository;
import com.ejudiciary.domain.repository.LitigantProfileRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.lookup.dto.LookupItem;
import com.ejudiciary.security.CurrentUser;

/** Dropdown data for UC-02, UC-04 and UC-12: active users of one role (ADMIN and CLERK only). */
@Service
@Transactional(readOnly = true)
public class LookupService {

    private final UserAccountRepository users;
    private final JudgeProfileRepository judgeProfiles;
    private final LawyerProfileRepository lawyerProfiles;
    private final LitigantProfileRepository litigantProfiles;

    public LookupService(UserAccountRepository users, JudgeProfileRepository judgeProfiles,
            LawyerProfileRepository lawyerProfiles, LitigantProfileRepository litigantProfiles) {
        this.users = users;
        this.judgeProfiles = judgeProfiles;
        this.lawyerProfiles = lawyerProfiles;
        this.litigantProfiles = litigantProfiles;
    }

    public List<LookupItem> judges(CurrentUser caller) {
        return items(caller, Role.JUDGE, ids -> judgeProfiles.findAllById(ids).stream()
                .collect(Collectors.toMap(JudgeProfile::getUserId, JudgeProfile::getJudgeNumber)));
    }

    public List<LookupItem> lawyers(CurrentUser caller) {
        return items(caller, Role.LAWYER, ids -> lawyerProfiles.findAllById(ids).stream()
                .collect(Collectors.toMap(LawyerProfile::getUserId, LawyerProfile::getBarNumber)));
    }

    public List<LookupItem> litigants(CurrentUser caller) {
        return items(caller, Role.LITIGANT, ids -> litigantProfiles.findAllById(ids).stream()
                .collect(Collectors.toMap(LitigantProfile::getUserId, LitigantProfile::getLitigantNumber)));
    }

    private List<LookupItem> items(CurrentUser caller, Role role,
            Function<List<Long>, java.util.Map<Long, String>> numbersOf) {
        if (caller.role() != Role.ADMIN && caller.role() != Role.CLERK) {
            throw new ForbiddenException("Your role is not allowed to perform this action");
        }
        List<UserAccount> active = users.findByRole(role).stream().filter(UserAccount::isActive).toList();
        var numbers = numbersOf.apply(active.stream().map(UserAccount::getId).toList());
        return active.stream()
                .sorted(Comparator.comparing(UserAccount::getDisplayName, String.CASE_INSENSITIVE_ORDER))
                // a user without a profile row still appears; fall back to the username
                .map(u -> new LookupItem(u.getId(), u.getDisplayName(), numbers.getOrDefault(u.getId(), u.getUsername())))
                .toList();
    }
}
