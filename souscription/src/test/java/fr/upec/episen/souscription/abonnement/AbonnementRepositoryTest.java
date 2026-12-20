package fr.upec.episen.souscription.abonnement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** "Active subscription" rule, checked against the real schema (H2 locally, PostgreSQL in the CI). */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AbonnementRepositoryTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-20T10:00:00Z");
    private static final Duration JOUR = Duration.ofDays(1);

    @Autowired
    private AbonnementRepository repository;

    @Test
    void abonnementEnCoursEstActif() {
        repository.saveAndFlush(new Abonnement("u-1", "MENSUEL", MAINTENANT.minus(JOUR), MAINTENANT.plus(JOUR)));

        assertThat(repository.existeActif("u-1", MAINTENANT)).isTrue();
    }

    @Test
    void abonnementExpireOuFuturNEstPasActif() {
        repository.saveAndFlush(new Abonnement("u-2", "MENSUEL", MAINTENANT.minus(JOUR.multipliedBy(30)), MAINTENANT.minus(JOUR)));
        repository.saveAndFlush(new Abonnement("u-2", "MENSUEL", MAINTENANT.plus(JOUR), MAINTENANT.plus(JOUR.multipliedBy(30))));

        assertThat(repository.existeActif("u-2", MAINTENANT)).isFalse();
    }

    @Test
    void abonnementSuspenduOuResilieNEstPasActif() {
        Abonnement suspendu = new Abonnement("u-3", "MENSUEL", MAINTENANT.minus(JOUR), MAINTENANT.plus(JOUR));
        suspendu.suspendre();
        Abonnement resilie = new Abonnement("u-3", "ANNUEL", MAINTENANT.minus(JOUR), MAINTENANT.plus(JOUR));
        resilie.resilier();
        repository.saveAndFlush(suspendu);
        repository.saveAndFlush(resilie);

        assertThat(repository.existeActif("u-3", MAINTENANT)).isFalse();
    }

    @Test
    void autreUsagerSansAbonnement() {
        repository.saveAndFlush(new Abonnement("u-4", "MENSUEL", MAINTENANT.minus(JOUR), MAINTENANT.plus(JOUR)));

        assertThat(repository.existeActif("inconnu", MAINTENANT)).isFalse();
    }

    @Test
    void regleEnMemoireIdentiqueALaRequete() {
        Abonnement a = new Abonnement("u-5", "MENSUEL", MAINTENANT, MAINTENANT.plus(JOUR));

        assertThat(a.estActifA(MAINTENANT)).isTrue();                   // start included
        assertThat(a.estActifA(MAINTENANT.plus(JOUR))).isFalse();       // end excluded
        assertThat(a.estActifA(MAINTENANT.minusSeconds(1))).isFalse();
    }
}
