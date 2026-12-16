package com.joutio.bff.moderation.application.port.out;

import com.joutio.identity.domain.query.AdminUser;
import com.joutio.identity.domain.query.UserQuery;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.architecture.hexagonal.SecondaryPort;

import java.util.concurrent.CompletableFuture;

/** Le catalogue des comptes, tel qu'identity le sert. */
@SecondaryPort
public interface AdminUserPort {

    CompletableFuture<SearchResponse<AdminUser>> search(UserQuery.GetAdminUserPageQuery query);
}
