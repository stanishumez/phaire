package org.humez.phaire.console.interfaces.rest.policy;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "policies")
class PolicyEntity {
    @Id String id;
    String label;
    @Column(columnDefinition = "TEXT") String content;
    Instant updatedAt;
    String updatedBy;
}
