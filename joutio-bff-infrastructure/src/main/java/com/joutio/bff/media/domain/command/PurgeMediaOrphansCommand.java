package com.joutio.bff.media.domain.command;

import org.jmolecules.architecture.cqrs.Command;

/** Purge des orphelins du stockage, demandée depuis la console : objets sans ligne et lignes sans objet. */
@Command
public record PurgeMediaOrphansCommand() {
}
