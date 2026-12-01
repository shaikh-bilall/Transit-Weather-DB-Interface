package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;
import java.util.List;
import java.util.Optional;
import transitWeatherProject.logic.domain.ParameterSpec;

/**
 * What every database's version of a query shares: its title, description and
 * logical parameters. A parameter without a default source starts as null, which
 * turns its filter off.
 */
public record QueryDefinition(String id, String title, String description, List<ParameterSpec> parameters,
                              List<Optional<DefaultSource>> defaults) {

    public QueryDefinition {
        checkQueryDefinition(id, title, description, parameters, defaults);
        parameters = List.copyOf(parameters);
        defaults = List.copyOf(defaults);
    }

    public List<String> parameterNames() {
        return parameters.stream().map(ParameterSpec::name).toList();
    }

    private static void checkQueryDefinition(String id, String title, String description,
                                             List<ParameterSpec> parameters,
                                             List<Optional<DefaultSource>> defaults) {
        Preconditions.checkNotNull(id, "QueryDefinition: id must not be null");
        Preconditions.checkNotNull(title, "QueryDefinition: title must not be null");
        Preconditions.checkNotNull(description, "QueryDefinition: description must not be null");
        Preconditions.checkNotNull(parameters, "QueryDefinition: parameters must not be null");
        Preconditions.checkNotNull(defaults, "QueryDefinition: defaults must not be null");
        Preconditions.checkArgument(parameters.size() == defaults.size(),
                "QueryDefinition: one default per parameter");
    }
}
