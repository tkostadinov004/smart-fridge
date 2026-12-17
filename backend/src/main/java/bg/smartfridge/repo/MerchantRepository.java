package bg.smartfridge.repo;

import bg.smartfridge.domain.Merchant;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {
}
