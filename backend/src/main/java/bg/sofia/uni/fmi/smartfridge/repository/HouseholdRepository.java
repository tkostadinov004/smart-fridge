package bg.sofia.uni.fmi.smartfridge.repository;

import bg.sofia.uni.fmi.smartfridge.model.Household;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HouseholdRepository extends JpaRepository<Household, UUID> {

    Optional<Household> findByInviteCode(String inviteCode);

    /**
     * Finds a household and locks it for writing until the end of the current transaction.
     *
     * @param id the id of the household
     * @return the household, or an empty {@link Optional} if it does not exist
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select h from Household h where h.id = :id")
    Optional<Household> lockById(@Param("id") UUID id);

    /**
     * Returns the ids of all households.
     *
     * @return a list of household ids
     */
    @Query("select h.id from Household h order by h.id")
    List<UUID> findAllIds();
}
