package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import transitWeatherProject.logic.domain.ColumnRef;
import transitWeatherProject.logic.domain.ParameterSpec;
import transitWeatherProject.logic.domain.ParameterType;
import transitWeatherProject.utils.ClasspathResources;

/**
 * Reads the query specs that every database shares, one properties file per query:
 *
 * <pre>
 * title=...
 * description=...
 * parameters=StartDate, Route
 * StartDate.label=First date
 * StartDate.type=DATE
 * StartDate.default=MIN TimeAndWeather.Date
 * Route.label=Route number
 * Route.type=TEXT
 * </pre>
 *
 * <p>A number may also have a minimum and a maximum, and a fixed default such as
 * {@code Cutoff.default=3.0}. Each menu lists its queries' ids, one per line, in the
 * order they're shown.
 */
public final class QueryDefinitions {

    public static final String PREDEFINED = "predefined";
    public static final String BROWSE = "browse";

    private static final String FOLDER = "/queries/";

    private QueryDefinitions() {
    }

    public static List<String> ids(String menu) throws IOException {
        Preconditions.checkArgument(PREDEFINED.equals(menu) || BROWSE.equals(menu),
                "QueryDefinitions.ids: menu must be predefined or browse");
        List<String> ids = new ArrayList<>();
        for (String line : ClasspathResources.readUtf8(FOLDER + menu + ".list").split("\n")) {
            String id = line.strip();
            if (!id.isEmpty() && !id.startsWith("#")) {
                ids.add(id);
            }
        }
        return ids;
    }

    public static QueryDefinition read(String id) throws IOException {
        Preconditions.checkNotNull(id, "QueryDefinitions.read: id must not be null");
        Properties spec = new Properties();
        spec.load(new StringReader(ClasspathResources.readUtf8(FOLDER + id + ".properties")));
        List<ParameterSpec> parameters = new ArrayList<>();
        List<Optional<DefaultSource>> defaults = new ArrayList<>();
        for (String name : parameterNames(spec)) {
            parameters.add(parameter(spec, name));
            defaults.add(defaultSource(spec, name));
        }
        return new QueryDefinition(id, required(spec, "title"), required(spec, "description"), parameters, defaults);
    }

    private static List<String> parameterNames(Properties spec) {
        List<String> names = new ArrayList<>();
        for (String name : spec.getProperty("parameters", "").split(",")) {
            if (!name.isBlank()) {
                names.add(name.strip());
            }
        }
        return names;
    }

    private static ParameterSpec parameter(Properties spec, String name) {
        return new ParameterSpec(name, required(spec, name + ".label"),
                ParameterType.valueOf(required(spec, name + ".type")),
                number(spec, name + ".minimum"), number(spec, name + ".maximum"), knownValues(spec, name));
    }

    private static Optional<ColumnRef> knownValues(Properties spec, String name) {
        String column = spec.getProperty(name + ".values");
        if (column == null) {
            return Optional.empty();
        }
        String[] tableAndColumn = column.strip().split("\\.");
        Preconditions.checkArgument(tableAndColumn.length == 2,
                "QueryDefinitions.read: %s.values must be written Table.Column", name);
        return Optional.of(new ColumnRef(tableAndColumn[0], tableAndColumn[1]));
    }

    private static Optional<BigDecimal> number(Properties spec, String key) {
        return Optional.ofNullable(spec.getProperty(key)).map(String::strip).map(BigDecimal::new);
    }

    private static Optional<DefaultSource> defaultSource(Properties spec, String name) {
        String source = spec.getProperty(name + ".default");
        if (source == null) {
            return Optional.empty();
        }
        String[] aggregateAndColumn = source.strip().split("\\s+");
        if (aggregateAndColumn.length == 1) {
            return Optional.of(new DefaultSource.Fixed(aggregateAndColumn[0]));
        }
        Preconditions.checkArgument(aggregateAndColumn.length == 2,
                "QueryDefinitions.read: a default must be a value, or MIN or MAX followed by Table.Column");
        String[] tableAndColumn = aggregateAndColumn[1].split("\\.");
        Preconditions.checkArgument(tableAndColumn.length == 2,
                "QueryDefinitions.read: a default's column must be written Table.Column");
        return Optional.of(new DefaultSource.ColumnEnd(isMaximum(aggregateAndColumn[0]), tableAndColumn[0],
                tableAndColumn[1]));
    }

    private static boolean isMaximum(String aggregate) {
        Preconditions.checkArgument(aggregate.equals("MIN") || aggregate.equals("MAX"),
                "QueryDefinitions.read: a default must start with MIN or MAX");
        return aggregate.equals("MAX");
    }

    private static String required(Properties spec, String key) {
        String value = spec.getProperty(key);
        Preconditions.checkArgument(value != null, "QueryDefinitions.read: the spec must set %s", key);
        return value.strip();
    }
}
