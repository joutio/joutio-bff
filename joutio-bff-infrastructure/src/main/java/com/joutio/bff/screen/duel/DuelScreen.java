package com.joutio.bff.screen.duel;

import com.joutio.bff.screen.shared.DuelPlayer;
import com.joutio.bff.screen.shared.DuelPlayerCard;
import com.joutio.bff.screen.shared.EquippedTitleItem;
import com.joutio.bff.screen.shared.GameSeats;
import com.joutio.bff.screen.shared.TopicItem;
import com.joutio.game.domain.model.BotDifficulty;
import com.joutio.game.domain.model.MediaUrl;
import com.joutio.game.domain.query.Game;
import com.joutio.game.domain.query.GameRound;
import com.joutio.microservice.core.domain.model.i18n.Language;
import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * L'arène d'un duel, vue par l'un de ses joueurs : ce qui ne bouge pas (sujet, les deux joueurs et leurs titres, niveau
 * du bot, images des questions) et son état ({@link DuelState}), ensuite poussé seul sur le canal de la partie.
 *
 * @param opponent          l'adversaire, {@code null} si son profil n'est plus servi (compte supprimé)
 * @param myTitle           le titre porté par le lecteur, montré au face-à-face
 * @param opponentTitle     le titre porté par l'adversaire
 * @param botDifficulty     niveau du bot d'un entraînement
 * @param questionImageUrls les images des questions, dans l'ordre des manches, que le client précharge pendant le
 *                          face-à-face : une connexion faible ne coûte pas de temps de réponse
 */
public record DuelScreen(String gameId,
                         TopicItem topic,
                         DuelPlayerCard me,
                         @Nullable DuelPlayerCard opponent,
                         @Nullable EquippedTitleItem myTitle,
                         @Nullable EquippedTitleItem opponentTitle,
                         @Nullable BotDifficulty botDifficulty,
                         List<String> questionImageUrls,
                         DuelState state) {

    public static DuelScreen of(Game game, GameSeats seats, TopicItem topic, Map<String, DuelPlayer> players,
                                Map<String, TopicItem> titleTopics, Language language) {
        DuelPlayer me = Objects.requireNonNull(players.get(seats.me().playerId().value()),
                "The reader of a duel has a profile");
        DuelPlayer opponent = players.get(seats.opponent().playerId().value());
        return new DuelScreen(
                game.gameId().value(),
                topic,
                me.card(),
                opponent == null ? null : opponent.card(),
                EquippedTitleItem.of(me.title(), titleTopics),
                opponent == null ? null : EquippedTitleItem.of(opponent.title(), titleTopics),
                game.botDifficulty(),
                imageUrlsOf(game),
                DuelState.of(game, seats, language));
    }

    /** Les sujets des titres portés par ces joueurs, à lire pour les nommer. */
    public static List<String> titleTopicIds(Collection<DuelPlayer> players) {
        return players.stream()
                .map(DuelPlayer::title)
                .filter(Objects::nonNull)
                .map(title -> title.topicId().value())
                .distinct()
                .toList();
    }

    private static List<String> imageUrlsOf(Game game) {
        return game.rounds().stream()
                .sorted(Comparator.comparingInt(round -> round.round().number()))
                .map(GameRound::imageUrl)
                .filter(Objects::nonNull)
                .map(MediaUrl::value)
                .toList();
    }
}
