package com.joutio.bff.contract;

import io.swagger.v3.core.jackson.TypeNameResolver;

/** Noms de schéma uniques pour les types imbriqués : {@code UserAccount.Suspension} → {@code UserAccountSuspension}. */
public final class SchemaNames extends TypeNameResolver {

    public String name(Class<?> type) {
        return getNameOfClass(type);
    }

    @Override
    protected String getNameOfClass(Class<?> type) {
        return type.isMemberClass() ? getNameOfClass(type.getEnclosingClass()) + type.getSimpleName()
                : type.getSimpleName();
    }
}
