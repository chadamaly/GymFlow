package fr.upec.episen.reservation.service;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Declenche periodiquement la recherche des cours vides a moins de 2 h de leur debut. */
@Component
@ConditionalOnProperty(name = "planning.alerte.enabled", havingValue = "true", matchIfMissing = true)
public class AlerteCoursVideScheduler {

    private final PlanningService planning;

    public AlerteCoursVideScheduler(PlanningService planning) {
        this.planning = planning;
    }

    @Scheduled(fixedDelayString = "${planning.alerte.intervalle:PT1M}", initialDelayString = "PT20S")
    public void verifier() {
        planning.alerterCoursVides();
    }
}
