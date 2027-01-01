package bg.sofia.uni.fmi.smartfridge.model.order;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.UuidGenerator;

import java.util.UUID;

import bg.sofia.uni.fmi.smartfridge.model.common.UuidV7;

@Entity
@Table(name = "order_check")
public class OrderCheck {

    @Id
    @UuidGenerator(algorithm = UuidV7.class)
    private UUID id;

    @JoinColumn(name = "order_id")
    @ManyToOne(fetch = FetchType.LAZY)
    private PurchaseOrder order;

    @Enumerated(EnumType.STRING)
    private CheckCode code;

    private boolean passed;
    private String message;

    public UUID getId() {
        return id;
    }

    public PurchaseOrder getOrder() {
        return order;
    }

    public void setOrder(PurchaseOrder order) {
        this.order = order;
    }

    public CheckCode getCode() {
        return code;
    }

    public void setCode(CheckCode code) {
        this.code = code;
    }

    public boolean isPassed() {
        return passed;
    }

    public void setPassed(boolean passed) {
        this.passed = passed;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
