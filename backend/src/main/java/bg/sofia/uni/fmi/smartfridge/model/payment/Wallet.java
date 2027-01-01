package bg.sofia.uni.fmi.smartfridge.model.payment;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.math.BigDecimal;
import java.util.UUID;

import bg.sofia.uni.fmi.smartfridge.model.common.UuidV7;

@Entity
@Table(name = "wallet")
public class Wallet {

    @Id
    @UuidGenerator(algorithm = UuidV7.class)
    private UUID id;

    private UUID householdId;
    private BigDecimal balance;
    private BigDecimal held;

    public BigDecimal available() {
        return balance.subtract(held);
    }

    public UUID getId() {
        return id;
    }

    public UUID getHouseholdId() {
        return householdId;
    }

    public void setHouseholdId(UUID householdId) {
        this.householdId = householdId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance;
    }

    public BigDecimal getHeld() {
        return held;
    }

    public void setHeld(BigDecimal held) {
        this.held = held;
    }
}
