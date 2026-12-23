package com.joutio.bff.action.room;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.matchmaking.domain.command.RoomCommand;
import com.joutio.matchmaking.domain.identifier.PlayerIdentifier;
import com.joutio.matchmaking.domain.identifier.RoomIdentifier;
import com.joutio.matchmaking.domain.model.RoomCancelReason;
import jakarta.validation.Valid;
import org.axonframework.commandhandling.gateway.CommandGateway;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * {@code /api/rooms} — les actions d'une salle, au nom du joueur connecté. Le BFF ne juge rien : il nomme la salle
 * créée, et matchmaking refuse ce qui ne tient pas (sujet jouable, plafonds du plan, initiateur seul à annuler,
 * cadence des appels) ; son refus est traduit par le SDK au statut de sa catégorie.
 */
@RestController
@RequestMapping("/api/rooms")
public class RoomController {

    private final CommandGateway commands;

    public RoomController(CommandGateway commands) {
        this.commands = commands;
    }

    /** Crée un salon partagé ou un entraînement ; {@code Location} désigne l'écran du salon. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CompletableFuture<ResponseEntity<RoomCreated>> create(@Valid @RequestBody CreateRoomRequest request,
                                                                 SessionPlayer player) {
        RoomIdentifier roomId = new RoomIdentifier(UUID.randomUUID().toString());
        return send(request.toCommand(roomId, player)).thenApply(_ -> ResponseEntity
                .created(URI.create("/api/screens/rooms/" + roomId.value()))
                .body(RoomCreated.of(roomId)));
    }

    /** L'initiateur annule sa salle, tant qu'elle n'est pas terminée. */
    @DeleteMapping("/{roomId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> cancel(@PathVariable String roomId, SessionPlayer player) {
        return send(new RoomCommand.CancelRoomCommand(new RoomIdentifier(roomId), playerOf(player),
                RoomCancelReason.PLAYER_CANCELLED));
    }

    /** Un joueur présent appelle l'autre, absent (« wizz »), au plus toutes les 10 s. */
    @PostMapping("/{roomId}/reminders")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public CompletableFuture<Void> remind(@PathVariable String roomId, SessionPlayer player) {
        return send(new RoomCommand.RemindRoomCommand(new RoomIdentifier(roomId), playerOf(player)));
    }

    private CompletableFuture<Void> send(RoomCommand command) {
        return commands.send(command).thenAccept(_ -> {
        });
    }

    /** Le joueur connecté, tel que matchmaking le nomme. */
    private static PlayerIdentifier playerOf(SessionPlayer player) {
        return new PlayerIdentifier(player.userId().value());
    }
}
