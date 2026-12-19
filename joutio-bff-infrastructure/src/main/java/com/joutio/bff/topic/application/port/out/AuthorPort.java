package com.joutio.bff.topic.application.port.out;

import com.joutio.bff.account.domain.model.SessionPlayer;
import com.joutio.bff.topic.application.aggregate.Author;
import com.joutio.bff.topic.domain.command.AuthorCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** L'auteur, chargé chez les propriétaires de ses données pour juger une commande ou signer un demandeur. */
@SecondaryPort
public interface AuthorPort {

    /**
     * L'auteur de la commande et le sujet qu'elle vise : son plan (créateur, Premium du créateur, sujets publiés ;
     * vide pour un sujet ou une question inconnus) et, pour une commande qui ajoute une question ou publie, ses
     * questions.
     */
    CompletableFuture<Author> author(AuthorCommand command);

    /** L'auteur seul, tel que le jeton et le compte du joueur connecté le décrivent. */
    CompletableFuture<Author> author(SessionPlayer player);
}
