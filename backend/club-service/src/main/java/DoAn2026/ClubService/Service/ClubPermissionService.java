package DoAn2026.ClubService.Service;

import DoAn2026.ClubService.Entity.Club;
import DoAn2026.ClubService.Entity.ClubEvent;
import DoAn2026.ClubService.Entity.ClubMember;
import DoAn2026.ClubService.Enums.ClubEventStatus;
import DoAn2026.ClubService.Enums.ClubPermission;
import DoAn2026.ClubService.Enums.ClubRole;
import DoAn2026.ClubService.Enums.ClubStatus;
import DoAn2026.ClubService.Exception.ClubErrorCode;
import DoAn2026.ClubService.Repository.ClubMemberRepository;
import DoAn2026.ClubService.Repository.ClubRepository;
import DoAn2026.Common.Exception.AppException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Nơi duy nhất kiểm tra quyền trong CLB: vai trò → tập quyền khai báo ở ClubRole, cộng các quy tắc theo người tạo
 * (sự kiện của mình). Vai trò không nằm trong JWT mà đọc từ club_members ở mỗi request, nên cấp/thu hồi quyền có
 * hiệu lực ngay. Admin hệ thống không có quyền gì trong CLB qua các API này.
 */
@Service
@RequiredArgsConstructor
public class ClubPermissionService {

    private final ClubRepository clubRepository;
    private final ClubMemberRepository memberRepository;

    // CLB đã xóa trả NOT_FOUND như không tồn tại; CLB tạm khóa thì mọi thao tác bên trong đều bị chặn
    public Club requireActiveClub(String clubId) {
        Club club = clubRepository.findById(clubId)
                .filter(c -> c.getStatus() != ClubStatus.DELETED)
                .orElseThrow(() -> new AppException(ClubErrorCode.CLUB_NOT_FOUND));
        if (club.getStatus() == ClubStatus.SUSPENDED) {
            throw new AppException(ClubErrorCode.CLUB_SUSPENDED);
        }
        return club;
    }

    /**
     * Người gọi phải có quyền này trong CLB (tập quyền theo vai trò khai báo ở ClubRole). Thứ tự lỗi: CLB không tồn tại
     * hoặc đã xóa → CLUB_NOT_FOUND; bị khóa → CLUB_SUSPENDED; không phải thành viên → NOT_CLUB_MEMBER;
     * thiếu quyền → CLUB_PERMISSION_DENIED.
     *
     * @return dòng thành viên của người gọi, để nơi gọi dùng tiếp (ví dụ so cấp với người bị xóa)
     */
    public ClubMember require(String clubId, String userId, ClubPermission permission) {
        ClubMember member = requireMember(clubId, userId);
        if (!member.getRole().has(permission)) {
            throw new AppException(ClubErrorCode.CLUB_PERMISSION_DENIED);
        }
        return member;
    }

    /**
     * Chỉ cần là thành viên của CLB đang hoạt động, không cần quyền nào: rời CLB, thu hồi lời mời do chính mình gửi,
     * xóa buổi chạy do mình chia sẻ (quyền vốn có của mọi thành viên, không phải năng lực có thể tước). Cũng là bước đầu
     * của các thao tác theo người tạo (sửa / tạm dừng / hủy sự kiện), quyền kiểm tra tiếp ở requireCanManageEvent.
     */
    public ClubMember requireMember(String clubId, String userId) {
        requireActiveClub(clubId);
        return memberRepository.findByClubIdAndUserId(clubId, userId)
                .orElseThrow(() -> new AppException(ClubErrorCode.NOT_CLUB_MEMBER));
    }

    // Cho API xem công khai: không ném lỗi khi không phải thành viên
    public Optional<ClubMember> findMembership(String clubId, String userId) {
        return memberRepository.findByClubIdAndUserId(clubId, userId);
    }

    /**
     * Quản lý người khác (xóa khỏi CLB) phải cao hơn hẳn: Collaborator chỉ xóa được Member,
     * Leader xóa được Collaborator và Member. Cùng cấp không quản lý được nhau, kể cả chính mình.
     */
    public void requireCanManage(ClubMember actor, ClubMember target) {
        if (actor.getRole().getLevel() <= target.getRole().getLevel()) {
            throw new AppException(ClubErrorCode.CLUB_PERMISSION_DENIED);
        }
    }

    // ---------- Sự kiện ----------

    /**
     * Ai cũng thấy sự kiện đã đăng hoặc đã hủy; có EVENT_MANAGE_ANY (Leader) thấy tất cả để duyệt; có EVENT_MANAGE_OWN
     * (Collaborator) thấy thêm sự kiện mình tạo ở mọi trạng thái. Cùng quy tắc với ClubEventSpecifications.visibleTo
     * (danh sách): sửa một chỗ thì sửa cả chỗ kia.
     */
    public boolean canViewEvent(ClubMember viewer, ClubEvent event) {
        return event.getStatus() == ClubEventStatus.PUBLISHED || event.getStatus() == ClubEventStatus.CANCELLED
                || canManageEvent(viewer, event);
    }

    /**
     * Sửa / tạm dừng / tiếp tục / hủy sự kiện: EVENT_MANAGE_ANY với mọi sự kiện, EVENT_MANAGE_OWN với sự kiện mình tạo.
     * Xét theo vai trò hiện tại nên Collaborator bị hạ xuống Member thì mất quyền với sự kiện của mình.
     * Trạng thái nào được sửa/hủy kiểm tra ở service.
     */
    public void requireCanManageEvent(ClubMember actor, ClubEvent event) {
        if (!canManageEvent(actor, event)) {
            throw new AppException(ClubErrorCode.CLUB_PERMISSION_DENIED);
        }
    }

    private boolean canManageEvent(ClubMember member, ClubEvent event) {
        ClubRole role = member.getRole();
        return role.has(ClubPermission.EVENT_MANAGE_ANY)
                || role.has(ClubPermission.EVENT_MANAGE_OWN) && event.getCreatorId().equals(member.getUserId());
    }

    // ---------- Bài đăng, lịch tập ----------

    /**
     * Có CONTENT_MANAGE (Collaborator trở lên): sửa/xóa mọi bài đăng và lịch tập của CLB (người quản lý cần gỡ được nội dung
     * không phù hợp, không chỉ của mình), xem lịch tập đã tắt, xóa buổi chạy người khác chia sẻ.
     */
    public boolean has(ClubMember member, ClubPermission permission) {
        return member.getRole().has(permission);
    }
}
