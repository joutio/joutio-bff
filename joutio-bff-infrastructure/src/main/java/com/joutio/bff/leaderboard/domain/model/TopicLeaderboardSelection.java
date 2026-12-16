package com.joutio.bff.leaderboard.domain.model;

import com.joutio.leaderboard.domain.identifier.TopicIdentifier;
import com.joutio.leaderboard.domain.model.LeaderboardPeriod;
import org.jmolecules.ddd.types.ValueObject;

/**
 * Le classement d'un sujet demandé par un lecteur : sa période, la portée à résoudre pour lui, et la page.
 *
 * @param topicId le sujet
 * @param period  depuis toujours, ou un mois
 * @param scope   monde, abonnements ou pays du lecteur
 * @param page    numéro de page, à partir de 0
 * @param size    taille de la page
 */
public record TopicLeaderboardSelection(TopicIdentifier topicId,
                                        LeaderboardPeriod period,
                                        LeaderboardScope scope,
                                        int page,
                                        int size) implements ValueObject {
}
