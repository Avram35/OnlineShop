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

@Entity
public class BackupCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserAccountId")
    private UserAccount userAccount;

    @Column(columnDefinition = "CHAR(64)")
    private String codeHash;

    private LocalDateTime usedAt;

    protected BackupCode()
    {
    }

    public BackupCode(UserAccount userAccount, String codeHash)
    {
        this.userAccount = userAccount;
        this.codeHash = codeHash;
    }

    public Long getId() { return id; }

    public UserAccount getUserAccount() { return userAccount; }

    public String getCodeHash() { return codeHash; }

    public LocalDateTime getUsedAt() { return usedAt; }
}
