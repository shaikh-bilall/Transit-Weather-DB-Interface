package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ParameterSpec;

import java.util.List;
import java.util.Optional;

/**
 * What every database's version of a query shares.
 * This class stores an immutable copy of the data and does not allow any modifications.
 *
 * @param id          the query's identifier
 * @param title       the query's name as shown in a menu
 * @param description what the query answers
 * @param parameters  the query's parameters
 * @param defaults    where each parameter's default comes from, if it has one
 */
public record QueryDefinition(
    String id,
    String title,
    String description,
    List<ParameterSpec> parameters,
    List<Optional<DefaultSource>> defaults
) {

    /**
     * Stores what every database's version of a query shares.
     *
     * @param id          the query's identifier
     * @param title       the query's name as shown in a menu
     * @param description what the query answers
     * @param parameters  the query's parameters
     * @param defaults    where each parameter's default comes from, if it has one
     */
    public QueryDefinition {
        checkQueryDefinition(
            id,
            title,
            description,
            parameters,
            defaults
        );

        parameters = List.copyOf(parameters);
        defaults = List.copyOf(defaults);
    }

    /**
     * @return the names of the query's parameters, in order
     */
    public List<String> parameterNames() {
        return parameters.stream().map(ParameterSpec::name).toList();
    }

    // Checks that there is one default source per parameter.
    private static void checkQueryDefinition(
        final String id,
        final String title,
        final String description,
        final List<ParameterSpec> parameters,
        final List<Optional<DefaultSource>> defaults
    ) {
        Preconditions.checkNotNull(
            id,
            "QueryDefinition: id must not be null"
        );
        Preconditions.checkNotNull(
            title,
            "QueryDefinition: title must not be null"
        );
        Preconditions.checkNotNull(
            description,
            "QueryDefinition: description must not be null"
        );
        Preconditions.checkNotNull(
            parameters,
            "QueryDefinition: parameters must not be null"
        );
        Preconditions.checkNotNull(
            defaults,
            "QueryDefinition: defaults must not be null"
        );
        Preconditions.checkArgument(
            parameters.size() == defaults.size(),
            "QueryDefinition: one default per parameter"
        );
    }
}
