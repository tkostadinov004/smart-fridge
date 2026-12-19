package bg.smartfridge.repository;

import bg.smartfridge.model.payment.Wallet;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface WalletRepository extends JpaRepository<Wallet, Long> {

    Optional<Wallet> findByHouseholdId(Long householdId);
}
