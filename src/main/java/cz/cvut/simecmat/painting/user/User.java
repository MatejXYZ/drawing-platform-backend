package cz.cvut.simecmat.painting.user;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UuidGenerator;
import org.hibernate.generator.EventType;

import java.time.Instant;
import java.util.UUID;

@Getter
@Entity
@Table(name = "users")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User {
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(nullable = false, length = 100)
    private String username;

    @Setter
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role =  Role.USER;

    @Column(nullable = false)
    private String oidcIssuer;

    @Column(nullable = false)
    private String oidcSubject;

    @Generated(event = EventType.INSERT)
    @Column(name = "registered_at", insertable = false, updatable = false)
    private Instant registeredAt;

    public User(String username, String oidcIssuer, String oidcSubject) {
        this.username = username;
        this.oidcIssuer = oidcIssuer;
        this.oidcSubject = oidcSubject;
    }
}
