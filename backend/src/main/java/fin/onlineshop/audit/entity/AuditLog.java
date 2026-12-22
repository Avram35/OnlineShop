package fin.onlineshop.audit.entity;

import fin.onlineshop.auth.entity.UserAccount;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Immutable
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserAccountId")
    private UserAccount userAccount;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    private AuditAction action;

    private String entity;

    @Column(columnDefinition = "TEXT")
    private String oldValue;

    @Column(columnDefinition = "TEXT")
    private String newValue;

    private String ipAddress;

    private LocalDateTime createdAt = LocalDateTime.now();

    protected AuditLog()
    {
    }

    public AuditLog(UserAccount userAccount, AuditAction action, String entity, String oldValue, String newValue, String ipAddress)
    {
        this.userAccount = userAccount;
        this.action = action;
        this.entity = entity;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.ipAddress = ipAddress;
    }

    public Long getId() { return id; }

    public UserAccount getUserAccount() { return userAccount; }

    public AuditAction getAction() { return action; }

    public String getEntity() { return entity; }

    public String getOldValue() { return oldValue; }

    public String getNewValue() { return newValue; }

    public String getIpAddress() { return ipAddress; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
