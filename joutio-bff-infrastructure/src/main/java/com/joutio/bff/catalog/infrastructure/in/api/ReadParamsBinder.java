package com.joutio.bff.catalog.infrastructure.in.api;

import com.joutio.bff.catalog.domain.declaration.QueryDeclaration;
import com.joutio.bff.shared.domain.exception.BffError;
import com.joutio.bff.shared.domain.exception.BffProblem;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.core.ResolvableType;
import org.springframework.core.convert.ConversionService;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.stereotype.Component;
import org.springframework.validation.DataBinder;
import org.springframework.validation.FieldError;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Lie les paramètres d'URL d'une lecture ponctuelle à son record et les valide (Bean Validation). */
@Component
@PrimaryAdapter
public class ReadParamsBinder {

    private final Validator validator;
    private final ConversionService conversion = new DefaultFormattingConversionService();

    public ReadParamsBinder(Validator validator) {
        this.validator = validator;
    }

    /** Les paramètres liés et validés ; {@code INVALID_REQUEST_PARAMETER} sur le premier paramètre refusé. */
    public <P> P bind(QueryDeclaration<P> read, Map<String, List<String>> params) {
        DataBinder binder = new DataBinder(null);
        binder.setTargetType(ResolvableType.forClass(read.paramsType()));
        binder.setConversionService(conversion);
        binder.construct(resolver(params));
        FieldError unreadable = binder.getBindingResult().getFieldError();
        if (unreadable != null) {
            throw invalid(unreadable.getField(), unreadable.getField() + " is missing or unreadable");
        }
        P value = read.paramsType().cast(binder.getTarget());
        Set<ConstraintViolation<P>> violations = validator.validate(value);
        if (!violations.isEmpty()) {
            ConstraintViolation<P> violation = violations.iterator().next();
            String parameter = violation.getPropertyPath().toString();
            throw invalid(parameter, parameter + " " + violation.getMessage());
        }
        return value;
    }

    private static DataBinder.ValueResolver resolver(Map<String, List<String>> params) {
        return new DataBinder.ValueResolver() {
            @Override
            public Object resolveValue(String name, Class<?> type) {
                return raw(params.getOrDefault(name, List.of()));
            }

            @Override
            public Set<String> getNames() {
                return params.keySet();
            }
        };
    }

    /** Une valeur seule reste une chaîne : une liste peut s'écrire `a,b` ou en répétant le paramètre. */
    private static Object raw(List<String> values) {
        if (values.isEmpty()) {
            return null;
        }
        if (values.size() == 1) {
            return values.getFirst();
        }
        return values.toArray(String[]::new);
    }

    private static BffProblem invalid(String parameter, String detail) {
        return BffError.INVALID_REQUEST_PARAMETER.problem(detail).with("parameter", parameter);
    }
}
