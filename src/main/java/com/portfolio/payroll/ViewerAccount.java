package com.portfolio.payroll;

import jakarta.persistence.*;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name="viewer_accounts")
class ViewerAccount {
    @Id @Column(length=32) String username;
    @Column(name="password_hash", nullable=false, length=60) String passwordHash;
    @Column(name="created_at", nullable=false) Instant createdAt;

    protected ViewerAccount() {}
    ViewerAccount(String username, String passwordHash) {
        this.username=username;
        this.passwordHash=passwordHash;
        this.createdAt=Instant.now();
    }
}

interface ViewerAccountRepository extends JpaRepository<ViewerAccount,String> {}
