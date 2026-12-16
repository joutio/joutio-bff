package com.joutio.bff.moderation.application.port.in;

import com.joutio.bff.moderation.domain.model.SearchAdminUsersQuery;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.concurrent.CompletableFuture;

/** Chercher dans le catalogue des comptes ({@code admin-users}). */
@PrimaryPort
public interface SearchAdminUsersUseCase {

    /** Une page des comptes ; vide, sans rien demander à identity, pour une liste d'ids vide. */
    CompletableFuture<SearchResponse<AdminUser>> search(SearchAdminUsersQuery query);
}
