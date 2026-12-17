package DoAn2026.ClubService.Enums;

import java.util.Arrays;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

import static DoAn2026.ClubService.Enums.ClubPermission.*;

/**
 * Vai trò trong một CLB và tập quyền của nó: nguồn sự thật duy nhất cho câu hỏi "vai trò này làm được gì".
 * Mỗi vai trò khai báo quyền của riêng nó; quyền thực tế gộp thêm quyền của mọi vai trò cấp thấp hơn
 * (Leader ⊃ Collaborator ⊃ Member). level dùng để so cấp khi quản lý người khác (ClubPermissionService.requireCanManage).
 * Không nằm trong JWT: kiểm tra tại mỗi request qua ClubPermissionService để đổi vai trò có hiệu lực ngay.
 */
public enum ClubRole {
    MEMBER(1, EnumSet.of(CLUB_VIEW, MEMBER_INVITE, EVENT_PARTICIPATE, ACTIVITY_SHARE)),
    COLLABORATOR(2, EnumSet.of(JOIN_REQUEST_REVIEW, INVITATION_MANAGE, MEMBER_REMOVE, EVENT_CREATE, EVENT_MANAGE_OWN,
            CONTENT_MANAGE, RUN_REVIEW)),
    LEADER(3, EnumSet.of(CLUB_UPDATE, CLUB_DELETE, MEMBER_CHANGE_ROLE, LEADERSHIP_TRANSFER, EVENT_PUBLISH_DIRECTLY,
            EVENT_REVIEW, EVENT_MANAGE_ANY, EVENT_FINISH));

    private final int level;
    private final Set<ClubPermission> ownPermissions;
    // Gộp quyền các cấp ≤ vai trò này; tính một lần trong khối static (lúc đó mọi hằng số đã khởi tạo)
    private Set<ClubPermission> permissions;

    static {
        for (ClubRole role : values()) {
            EnumSet<ClubPermission> all = EnumSet.noneOf(ClubPermission.class);
            for (ClubRole lower : values()) {
                if (role.atLeast(lower)) {
                    all.addAll(lower.ownPermissions);
                }
            }
            role.permissions = Collections.unmodifiableSet(all);
        }
    }

    ClubRole(int level, Set<ClubPermission> ownPermissions) {
        this.level = level;
        this.ownPermissions = ownPermissions;
    }

    public int getLevel() {
        return level;
    }

    public boolean atLeast(ClubRole other) {
        return level >= other.level;
    }

    /** Mọi quyền của vai trò này, kể cả quyền kế thừa từ vai trò cấp thấp hơn. Tập bất biến. */
    public Set<ClubPermission> permissions() {
        return permissions;
    }

    public boolean has(ClubPermission permission) {
        return permissions.contains(permission);
    }

    /** Các vai trò có quyền này, ví dụ để chọn người nhận thông báo (người duyệt yêu cầu tham gia, người xử lý cờ...). */
    public static Set<ClubRole> rolesWith(ClubPermission permission) {
        EnumSet<ClubRole> roles = EnumSet.noneOf(ClubRole.class);
        Arrays.stream(values()).filter(r -> r.has(permission)).forEach(roles::add);
        return Collections.unmodifiableSet(roles);
    }
}
