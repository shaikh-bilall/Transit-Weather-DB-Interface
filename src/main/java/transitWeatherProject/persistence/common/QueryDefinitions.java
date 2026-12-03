package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.utils.ClasspathResources;

import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

/**
 * Reads the query specs and menus that every database shares.
 */
public final class QueryDefinitions {

    /**
     * The menu of predefined queries.
     */
    public static final String PREDEFINED = "predefined";
    /**
     * The menu of queries that browse each table.
     */
    public static final String BROWSE = "browse";

    private static final String FOLDER = "/queries/";

    // Prevents instantiation.
    private QueryDefinitions() {
    }

    /**
     * Lists the queries of one menu.
     *
     * @param menu {@link #PREDEFINED} or {@link #BROWSE}
     * @return the queries' identifiers, in menu order
     */
    public static List<String> ids(
        final String menu
    )
        throws IOException
    {
        Preconditions.checkArgument(
            PREDEFINED.equals(menu) || BROWSE.equals(menu),
            "QueryDefinitions.ids: menu must be predefined or browse"
        );

        final List<String> ids = new ArrayList<>();
        for (String line : ClasspathResources.readUtf8(FOLDER + menu + ".list").split("\n")) {
            final String id = line.strip();
            if (
                !id.isEmpty() &&
                !id.startsWith("#")
            ) {
                ids.add(id);
            }
        }
        return ids;
    }

    /**
     * Reads one query's spec.
     *
     * @param id the query's identifier
     * @return the query's definition
     */
    public static QueryDefinition read(
        final String id
    )
        throws IOException
    {
        Preconditions.checkNotNull(
            id,
            "QueryDefinitions.read: id must not be null"
        );

        final Properties spec = new Properties();
        spec.load(new StringReader(ClasspathResources.readUtf8(FOLDER + id + ".properties")));

        final List<ParameterSpec> parameters = new ArrayList<>();
        final List<Optional<DefaultSource>> defaults = new ArrayList<>();
        for (String name : parameterNames(spec)) {
            parameters.add(parameter(spec, name));
            defaults.add(defaultSource(spec, name));
        }

        return new QueryDefinition(
            id,
            required(spec, "title"),
            required(spec, "description"),
            parameters,
            defaults
        );
    }

    // Returns the names of the spec's parameters, in order.
    private static List<String> parameterNames(
        final Properties spec
    ) {
        final List<String> names = new ArrayList<>();
        for (String name : spec.getProperty("parameters", "").split(",")) {
            if (!name.isBlank()) {
                names.add(name.strip());
            }
        }
        return names;
    }

    // Reads one parameter from the spec.
    private static ParameterSpec parameter(
        final Properties spec,
        final String name
    ) {
        return new ParameterSpec(
            name,
            required(spec, name + ".label"),
            ParameterType.valueOf(required(spec, name + ".type")),
            number(spec, name + ".minimum"),
            number(spec, name + ".maximum"),
            knownValues(spec, name)
        );
    }

    // Reads the column a parameter's values come from, if the spec names one.
    private static Optional<ColumnRef> knownValues(
        final Properties spec,
        final String name
    ) {
        final String column = spec.getProperty(name + ".values");

        final Optional<ColumnRef> knownValues;
        if (column == null) {
            knownValues = Optional.empty();
        } else {
            final String[] tableAndColumn = column.strip().split("\\.");
            Preconditions.checkArgument(
                tableAndColumn.length == 2,
                "QueryDefinitions.read: %s.values must be written Table.Column",
                name
            );
            knownValues = Optional.of(new ColumnRef(tableAndColumn[0], tableAndColumn[1]));
        }
        return knownValues;
    }

    // Reads a number from the spec, if it sets one.
    private static Optional<BigDecimal> number(
        final Properties spec,
        final String key
    ) {
        return Optional.ofNullable(spec.getProperty(key)).map(String::strip).map(BigDecimal::new);
    }

    // Reads where a parameter's default comes from, if the spec sets one.
    private static Optional<DefaultSource> defaultSource(
        final Properties spec,
        final String name
    ) {
        final String source = spec.getProperty(name + ".default");

        final Optional<DefaultSource> defaultSource;
        if (source == null) {
            defaultSource = Optional.empty();
        } else {
            final String[] aggregateAndColumn = source.strip().split("\\s+");
            if (aggregateAndColumn.length == 1) {
                defaultSource = Optional.of(new DefaultSource.Fixed(aggregateAndColumn[0]));
            } else {
                Preconditions.checkArgument(
                    aggregateAndColumn.length == 2,
                    "QueryDefinitions.read: a default must be a value, or MIN or MAX followed by Table.Column"
                );
                final String[] tableAndColumn = aggregateAndColumn[1].split("\\.");
                Preconditions.checkArgument(
                    tableAndColumn.length == 2,
                    "QueryDefinitions.read: a default's column must be written Table.Column"
                );
                defaultSource = Optional.of(new DefaultSource.ColumnEnd(
                    isMaximum(aggregateAndColumn[0]),
                    tableAndColumn[0],
                    tableAndColumn[1]
                ));
            }
        }
        return defaultSource;
    }

    // Tells whether a default is the column's largest value rather than its smallest.
    private static boolean isMaximum(
        final String aggregate
    ) {
        Preconditions.checkArgument(
            aggregate.equals("MIN") || aggregate.equals("MAX"),
            "QueryDefinitions.read: a default must start with MIN or MAX"
        );

        return aggregate.equals("MAX");
    }

    // Reads a setting the spec must have.
    private static String required(
        final Properties spec,
        final String key
    ) {
        final String value = spec.getProperty(key);
        Preconditions.checkArgument(
            value != null,
            "QueryDefinitions.read: the spec must set %s",
            key
        );

        return value.strip();
    }
}
