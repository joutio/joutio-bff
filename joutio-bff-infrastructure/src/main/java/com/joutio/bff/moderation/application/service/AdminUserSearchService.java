package com.joutio.bff.moderation.application.service;

import com.joutio.bff.moderation.domain.model.SearchAdminUsersQuery;
import com.joutio.bff.moderation.application.port.in.SearchAdminUsersUseCase;
import com.joutio.bff.moderation.application.port.out.AdminUserPort;
import com.joutio.identity.domain.query.AdminUser;
import com.joutio.microservice.core.infrastructure.in.api.response.SearchResponse;
import org.jmolecules.ddd.annotation.Service;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Le catalogue des comptes de la console : relayé à identity, sauf une sélection vide, servie sans le lire. */
@Service
public class AdminUserSearchService implements SearchAdminUsersUseCase {

    private final AdminUserPort adminUsers;

    public AdminUserSearchService(AdminUserPort adminUsers) {
        this.adminUsers = adminUsers;
    }

    @Override
    public CompletableFuture<SearchResponse<AdminUser>> search(SearchAdminUsersQuery query) {
        if (query.selectsNoUser()) {
            SearchResponse<AdminUser> empty = new SearchResponse<>(
                    List.of(),
                    query.page(),
                    query.size(),
                    0,
                    0,
                    List.of(),
                    true,
                    true,
                    true);
            return CompletableFuture.completedFuture(empty);
        }
        return adminUsers.search(query.toAdminUserPageQuery());
    }
}
