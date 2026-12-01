package fin.onlineshop.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;

import java.time.LocalDateTime;

// Tabela PasswordResetToken. Cuva se samo SHA-256 hash tokena, ne sam token.
@Entity
public class PasswordResetToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "UserAccountId")    
    private UserAccount userAccount;

    @Column(columnDefinition = "CHAR(64)") // bez ovoga validate ocekuje VARCHAR
    private String tokenHash;

    private LocalDateTime expiresAt;// sada + 1 sat

    private boolean used;

    protected PasswordResetToken() 
    {
        // za JPA
    }

    public PasswordResetToken(UserAccount userAccount, String tokenHash, LocalDateTime expiresAt) 
    {
        this.userAccount = userAccount;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }

    public UserAccount getUserAccount() { return userAccount; }

    public String getTokenHash() { return tokenHash; }

    public LocalDateTime getExpiresAt() { return expiresAt; }

    public boolean isUsed() { return used; }
    public void setUsed(boolean used) { this.used = used; }
}
