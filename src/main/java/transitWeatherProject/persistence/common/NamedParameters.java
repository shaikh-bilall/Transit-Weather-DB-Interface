package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;

import transitWeatherProject.logic.domain.PreparedQuery;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns SQL with named placeholders into SQL with positional ones.
 */
public final class NamedParameters {

    /**
     * The placeholder name of the row limit.
     */
    public static final String ROW_LIMIT = "RowLimit";

    /**
     * SQL with positional placeholders.
     * This class stores an immutable copy of the data and does not allow any modifications.
     *
     * @param sql          the SQL
     * @param bindingOrder for each placeholder, the parameter it takes, or {@link PreparedQuery#ROW_LIMIT}
     */
    public record PositionalSql(
        String sql,
        List<Integer> bindingOrder
    ) {

        /**
         * Stores SQL with positional placeholders.
         *
         * @param sql          the SQL
         * @param bindingOrder for each placeholder, the parameter it takes,
         *                     or {@link PreparedQuery#ROW_LIMIT}
         */
        public PositionalSql {
            checkPositionalSql(sql, bindingOrder);

            bindingOrder = List.copyOf(bindingOrder);
        }

        // Checks that the SQL and the binding order are given.
        private static void checkPositionalSql(
            final String sql,
            final List<Integer> bindingOrder
        ) {
            Preconditions.checkNotNull(
                sql,
                "PositionalSql: sql must not be null"
            );
            Preconditions.checkNotNull(
                bindingOrder,
                "PositionalSql: bindingOrder must not be null"
            );
        }
    }

    // Prevents instantiation.
    private NamedParameters() {
    }

    /**
     * Turns SQL with named placeholders into SQL with positional ones.
     *
     * @param namedSql       the SQL with named placeholders
     * @param parameterNames the query's parameters, in order
     * @return the SQL with positional placeholders
     */
    public static PositionalSql toPositional(
        final String namedSql,
        final List<String> parameterNames
    ) {
        Preconditions.checkNotNull(
            namedSql,
            "NamedParameters.toPositional: namedSql must not be null"
        );
        Preconditions.checkNotNull(
            parameterNames,
            "NamedParameters.toPositional: parameterNames must not be null"
        );
        Preconditions.checkArgument(
            !parameterNames.contains(ROW_LIMIT),
            "NamedParameters.toPositional: RowLimit is reserved for the row limit"
        );

        final StringBuilder sql = new StringBuilder(namedSql.length());
        final List<Integer> bindingOrder = new ArrayList<>();
        int i = 0;
        while (i < namedSql.length()) {
            final char c = namedSql.charAt(i);
            if (c == '\'') {
                i = copyStringLiteral(namedSql, i, sql);
            } else if (namedSql.startsWith("--", i)) {
                i = copyLineComment(namedSql, i, sql);
            } else if (
                c == ':' &&
                i + 1 < namedSql.length() &&
                Character.isLetter(namedSql.charAt(i + 1))
            ) {
                final int end = endOfName(namedSql, i + 1);
                bindingOrder.add(position(namedSql.substring(i + 1, end), parameterNames));
                sql.append('?');
                i = end;
            } else {
                Preconditions.checkArgument(
                    c != '?',
                    "NamedParameters.toPositional: placeholders must be named"
                );
                sql.append(c);
                i++;
            }
        }

        return new PositionalSql(sql.toString(), bindingOrder);
    }

    // Copies a string literal unchanged and returns the index after it.
    private static int copyStringLiteral(
        final String text,
        final int start,
        final StringBuilder out
    ) {
        final int end = text.indexOf('\'', start + 1);
        Preconditions.checkArgument(
            end >= 0,
            "NamedParameters.toPositional: unterminated string literal"
        );

        out.append(text, start, end + 1);
        return end + 1;
    }

    // Copies a line comment unchanged and returns the index after it.
    private static int copyLineComment(
        final String text,
        final int start,
        final StringBuilder out
    ) {
        final int newline = text.indexOf('\n', start);
        final int end = (newline < 0) ? text.length() : newline;
        out.append(text, start, end);
        return end;
    }

    // Returns the index just past a placeholder's name.
    private static int endOfName(
        final String text,
        final int start
    ) {
        int end = start;
        while (
            end < text.length() &&
            (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')
        ) {
            end++;
        }
        return end;
    }

    // Returns the parameter a placeholder takes.
    private static int position(
        final String name,
        final List<String> parameterNames
    ) {
        final int position;
        if (name.equals(ROW_LIMIT)) {
            position = PreparedQuery.ROW_LIMIT;
        } else {
            position = parameterNames.indexOf(name);
            Preconditions.checkArgument(
                position >= 0,
                "NamedParameters.toPositional: :%s isn't a parameter",
                name
            );
        }
        return position;
    }
}
