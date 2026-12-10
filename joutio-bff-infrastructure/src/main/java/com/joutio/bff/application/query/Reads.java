package com.joutio.bff.application.query;

import com.joutio.bff.application.command.Caller;
import com.joutio.bff.application.problem.BffError;
import com.joutio.bff.application.problem.BffProblem;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.axonframework.queryhandling.QueryGateway;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ResolvableType;
import org.springframework.core.convert.ConversionService;
import org.springframework.format.support.DefaultFormattingConversionService;
import org.springframework.stereotype.Service;
import org.springframework.validation.DataBinder;
import org.springframework.validation.FieldError;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/** Catalogue des lectures ponctuelles du BFF : lie les paramètres, les valide, et lit chez le service propriétaire. */
@Service
public class Reads {

    private final Map<String, Read<?>> reads = new HashMap<>();
    private final QueryGateway queryGateway;
    private final Validator validator;
    private final ConversionService conversion = new DefaultFormattingConversionService();

    @Autowired
    public Reads(ObjectProvider<Read<?>> reads, QueryGateway queryGateway, Validator validator) {
        this(reads.orderedStream().toList(), queryGateway, validator);
    }

    public Reads(List<Read<?>> reads, QueryGateway queryGateway, Validator validator) {
        this.queryGateway = queryGateway;
        this.validator = validator;
        for (Read<?> read : reads) {
            if (this.reads.putIfAbsent(read.name(), read) != null) {
                throw new IllegalStateException("Duplicated read " + read.name());
            }
        }
    }

    /** La réponse de la lecture, `null` quand il n'y a rien à rendre. */
    public CompletableFuture<Object> read(String name, Caller caller, Map<String, List<String>> params) {
        Read<?> read = reads.get(name);
        if (read == null) {
            return CompletableFuture.failedFuture(BffError.UNKNOWN_QUERY.problem().with("query", name));
        }
        if (read.adminOnly() && !caller.admin()) {
            return CompletableFuture.failedFuture(BffError.QUERY_FORBIDDEN.problem().with("query", name));
        }
        try {
            return run(read, caller.userId(), params);
        } catch (BffProblem problem) {
            return CompletableFuture.failedFuture(problem);
        }
    }

    private <P> CompletableFuture<Object> run(Read<P> read, String userId, Map<String, List<String>> params) {
        P value = bind(read, params);
        return read.run(queryGateway, userId, value)
                .toCompletableFuture()
                .thenApply(response -> response);
    }

    private <P> P bind(Read<P> read, Map<String, List<String>> params) {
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
                return raw(params.get(name));
            }

            @Override
            public Set<String> getNames() {
                return params.keySet();
            }
        };
    }

    /** Une valeur seule reste une chaîne : une liste peut s'écrire `a,b` ou en répétant le paramètre. */
    private static Object raw(List<String> values) {
        if (values == null || values.isEmpty()) {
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
