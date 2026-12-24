package com.paylink.catalog;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "billers")
public class Biller {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long billerId;

    /** Links the biller to its adapter in the integration module, for example ELECTROCO. */
    @Column(nullable = false, unique = true, length = 30)
    private String code;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ActiveStatus status;

    protected Biller() {
    }

    public Biller(String code, String name) {
        this.code = code;
        this.name = name;
        this.status = ActiveStatus.ACTIVE;
    }

    public void update(String newName, ActiveStatus newStatus) {
        this.name = newName;
        this.status = newStatus;
    }

    public Long getBillerId() {
        return billerId;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public ActiveStatus getStatus() {
        return status;
    }
}
