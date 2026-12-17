package bg.smartfridge.repo;

import bg.smartfridge.domain.Household;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface HouseholdRepository extends JpaRepository<Household, Long> {

    Optional<Household> findByInviteCode(String inviteCode);

    /**
     * Заключва домакинството за края на транзакцията. Всяка операция, която променя наличности, поръчки
     * или пари, започва с това заключване, така че за едно домакинство те се изпълняват една след друга.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> lockById(@Param("id") Long id);

    @Query("select h.id from Household h order by h.id")
    List<Long> findAllIds();
}
