package io.github.alejorom.demandflow.demands;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.stereotype.Component;

/** Test-only component proving that demands module components cannot bypass profile-scoped scanning. */
@Component("demandProfileProbe")
public class DemandProfileProbe {
    public DemandProfileProbe(EntityManagerFactory factory) { }
}
