package DoAn2026.UserService.Repository;

import DoAn2026.UserService.Configuration.UserConfig;
import DoAn2026.UserService.Entity.MedicalCondition;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface MedicalConditionRepository extends JpaRepository<MedicalCondition, Long> {

    @Cacheable(UserConfig.MEDICAL_CONDITIONS_CACHE)
    List<MedicalCondition> findByActiveTrueOrderByDisplayOrderAsc();

    List<MedicalCondition> findByCodeInAndActiveTrue(Collection<String> codes);
}
