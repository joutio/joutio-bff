package com.joutio.bff.room.application.port.out;

import com.joutio.bff.room.application.aggregate.Duelist;
import com.joutio.bff.room.domain.command.DuelistCommand;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le duelliste, chargé chez les propriétaires de ses données pour juger une commande. */
@SecondaryPort
public interface DuelistPort {

    /**
     * Le duelliste de la commande (le joueur connecté, avec son Premium) et ce qu'elle vise : le sujet, l'adversaire et
     * la partie d'origine d'un défi, la couverture du sujet d'une recherche ; lectures faites en parallèle.
     */
    CompletableFuture<Duelist> duelist(DuelistCommand command);
}
