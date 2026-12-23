package com.joutio.bff.screen.workshop;

import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.theme.domain.model.QuestionChoice;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Signalements d'une question : la question telle qu'elle est et telle qu'elle a été signalée (si elle a changé), les
 * signalements ouverts et leurs motifs, l'historique, et la file des questions signalées du sujet.
 *
 * @param queue     les questions signalées du sujet, dans l'ordre de la file (pour passer à la suivante)
 * @param reported  le contenu signalé (le signalement mis en avant, à défaut le plus récent ouvert), s'il diffère
 * @param reasons   les motifs des signalements ouverts, du plus cité
 * @param history   les signalements traités, {@code null} s'il n'y en a aucun
 * @param highlight le signalement d'où l'on vient (lien d'une notification)
 */
public record QuestionReportsScreen(TopicItem topic,
                                    List<String> queue,
                                    WorkshopQuestionView question,
                                    QuestionChoice correctAnswer,
                                    boolean suspended,
                                    @Nullable ReportedContentItem reported,
                                    List<OpenReportItem> open,
                                    List<ReasonCountItem> reasons,
                                    @Nullable ReportHistoryItem history,
                                    @Nullable String highlight) {
}
