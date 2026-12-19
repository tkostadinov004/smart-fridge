package bg.smartfridge.repository;

import bg.smartfridge.model.merchant.Merchant;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MerchantRepository extends JpaRepository<Merchant, Long> {
}
