package fin.onlineshop.cart.entity;

import fin.onlineshop.auth.entity.UserAccount;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

// Tabela Cart. Vlasnik je ili nalog (UserAccountId) ili gost (SessionToken).
// SessionToken je SHA-256 tokena iz kolacica, ne sam token: ako neko procita bazu, ne moze da preuzme tudju korpu.
@Entity
public class Cart {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "UserAccountId")
    private UserAccount userAccount;

    @Column(columnDefinition = "CHAR(64)") // bez ovoga validate ocekuje VARCHAR
    private String sessionToken;

    private LocalDateTime updatedAt = LocalDateTime.now();

    @OneToMany(mappedBy = "cart", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<CartItem> items = new ArrayList<>();

    protected Cart() {
        // za JPA
    }

    public static Cart forUser(UserAccount userAccount)
    {
        Cart cart = new Cart();
        cart.userAccount = userAccount;
        return cart;
    }

    public static Cart forGuest(String sessionTokenHash)
    {
        Cart cart = new Cart();
        cart.sessionToken = sessionTokenHash;
        return cart;
    }

    //gost se prijavio, a nalog jos nema korpu -> korpa gosta postaje korpa naloga
    public void assignTo(UserAccount userAccount)
    {
        this.userAccount = userAccount;
        this.sessionToken = null;
    }

    public void touch() { this.updatedAt = LocalDateTime.now(); }

    public Long getId() { return id; }

    public UserAccount getUserAccount() { return userAccount; }

    public String getSessionToken() { return sessionToken; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }

    public List<CartItem> getItems() { return items; }
}
