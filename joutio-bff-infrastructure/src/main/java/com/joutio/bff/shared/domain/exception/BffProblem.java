package com.joutio.bff.shared.domain.exception;

import com.joutio.microservice.core.domain.exception.BaseProblem;

import java.util.LinkedHashMap;
import java.util.Map;

/** Une erreur du catalogue {@link BffError}, levée par le BFF, avec son détail et son contexte. */
public final class BffProblem extends BaseProblem {

    private final BffError error;

    BffProblem(BffError error, String detail, Map<String, Object> context) {
        super(error.type(), error.category(), error.title(), detail, Map.copyOf(context));
        this.error = error;
    }

    public BffError error() {
        return error;
    }

    /** Le même problème avec une entrée de contexte de plus ; une valeur absente n'est pas ajoutée. */
    public BffProblem with(String key, Object value) {
        if (value == null) {
            return this;
        }
        Map<String, Object> context = new LinkedHashMap<>(getContext());
        context.put(key, value);
        return new BffProblem(error, getDetail(), context);
    }
}
