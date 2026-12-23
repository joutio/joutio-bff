package com.joutio.bff.action.profile;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.upstream.PlayerReads;
import com.joutio.player.domain.command.PlayerProfileCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBannerCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerBioCommand;
import com.joutio.player.domain.command.PlayerProfileCommand.UpdatePlayerCountryCommand;
import com.joutio.player.domain.identifier.PlayerIdentifier;
import com.joutio.player.domain.query.PseudonymAvailability;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/me/profile} — les champs du profil public du joueur connecté, un par ressource. Le BFF ne juge rien :
 * player valide chaque valeur et refuse ce qui ne tient pas (pseudonyme pris, forme invalide).
 */
@RestController
public class ProfileController {

    private final CommandGateway commands;
    private final PlayerReads players;

    public ProfileController(CommandGateway commands, PlayerReads players) {
        this.commands = commands;
        this.players = players;
    }

    @PutMapping("/api/me/profile/pseudonym")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> pseudonym(@Valid @RequestBody UpdatePlayerPseudonymRequest request,
                                             SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    @PutMapping("/api/me/profile/bio")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> bio(@Valid @RequestBody UpdatePlayerBioRequest request, SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    @DeleteMapping("/api/me/profile/bio")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearBio(SessionPlayer player) {
        PlayerIdentifier playerId = player.playerId();
        return send(UpdatePlayerBioCommand.of(playerId, playerId, null));
    }

    @PutMapping("/api/me/profile/country")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> country(@Valid @RequestBody UpdatePlayerCountryRequest request,
                                           SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    @DeleteMapping("/api/me/profile/country")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearCountry(SessionPlayer player) {
        PlayerIdentifier playerId = player.playerId();
        return send(UpdatePlayerCountryCommand.of(playerId, playerId, null));
    }

    @PutMapping("/api/me/profile/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> banner(@Valid @RequestBody UpdatePlayerBannerRequest request,
                                          SessionPlayer player) {
        return send(request.toCommand(player.playerId()));
    }

    @DeleteMapping("/api/me/profile/banner")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> clearBanner(SessionPlayer player) {
        PlayerIdentifier playerId = player.playerId();
        return send(UpdatePlayerBannerCommand.of(playerId, playerId, null));
    }

    /** Vérification en direct de l'édition du pseudonyme ; player en juge la forme et la disponibilité. */
    @GetMapping("/api/pseudonyms/{pseudonym}/availability")
    public CompletableFuture<PseudonymAvailability> availability(@PathVariable String pseudonym,
                                                                SessionPlayer player) {
        return players.pseudonymAvailability(player.userId(), pseudonym);
    }

    private CompletableFuture<Void> send(PlayerProfileCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }
}
