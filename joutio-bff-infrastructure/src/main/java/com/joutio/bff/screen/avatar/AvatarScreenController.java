package com.joutio.bff.screen.avatar;

import com.joutio.bff.account.domain.model.SessionPlayer;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.CompletableFuture;

/** L'éditeur d'avatar du joueur, relu à l'ouverture et aux signaux {@code LOCKER} et {@code PROGRESSION}. */
@RestController
public class AvatarScreenController {

    private final AvatarService avatar;

    public AvatarScreenController(AvatarService avatar) {
        this.avatar = avatar;
    }

    @GetMapping("/api/screens/avatar")
    public CompletableFuture<AvatarScreen> avatar(SessionPlayer player) {
        return avatar.screen(player.userId());
    }
}
