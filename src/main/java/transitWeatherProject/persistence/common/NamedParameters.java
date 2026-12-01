package transitWeatherProject.persistence.common;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.List;
import transitWeatherProject.logic.domain.PreparedQuery;

/**
 * Query files name their placeholders ({@code :StartDate}, and {@code :RowLimit} for
 * the row limit), so the order in which values are bound follows from the SQL and
 * never has to be written out by hand. A name may appear more than once.
 */
public final class NamedParameters {

    public static final String ROW_LIMIT = "RowLimit";

    public record PositionalSql(String sql, List<Integer> bindingOrder) {

        public PositionalSql {
            Preconditions.checkNotNull(sql, "PositionalSql: sql must not be null");
            Preconditions.checkNotNull(bindingOrder, "PositionalSql: bindingOrder must not be null");
            bindingOrder = List.copyOf(bindingOrder);
        }
    }

    private NamedParameters() {
    }

    public static PositionalSql toPositional(String namedSql, List<String> parameterNames) {
        Preconditions.checkNotNull(namedSql, "NamedParameters.toPositional: namedSql must not be null");
        Preconditions.checkNotNull(parameterNames, "NamedParameters.toPositional: parameterNames must not be null");
        Preconditions.checkArgument(!parameterNames.contains(ROW_LIMIT),
                "NamedParameters.toPositional: RowLimit is reserved for the row limit");
        StringBuilder sql = new StringBuilder(namedSql.length());
        List<Integer> bindingOrder = new ArrayList<>();
        int i = 0;
        while (i < namedSql.length()) {
            char c = namedSql.charAt(i);
            if (c == '\'') {
                i = copyStringLiteral(namedSql, i, sql);
            } else if (namedSql.startsWith("--", i)) {
                i = copyLineComment(namedSql, i, sql);
            } else if (c == ':' && i + 1 < namedSql.length() && Character.isLetter(namedSql.charAt(i + 1))) {
                int end = endOfName(namedSql, i + 1);
                bindingOrder.add(position(namedSql.substring(i + 1, end), parameterNames));
                sql.append('?');
                i = end;
            } else {
                Preconditions.checkArgument(c != '?', "NamedParameters.toPositional: placeholders must be named");
                sql.append(c);
                i++;
            }
        }
        return new PositionalSql(sql.toString(), bindingOrder);
    }

    private static int copyStringLiteral(String text, int start, StringBuilder out) {
        int end = text.indexOf('\'', start + 1);
        Preconditions.checkArgument(end >= 0, "NamedParameters.toPositional: unterminated string literal");
        out.append(text, start, end + 1);
        return end + 1;
    }

    private static int copyLineComment(String text, int start, StringBuilder out) {
        int end = text.indexOf('\n', start);
        end = end < 0 ? text.length() : end;
        out.append(text, start, end);
        return end;
    }

    private static int endOfName(String text, int start) {
        int end = start;
        while (end < text.length() && (Character.isLetterOrDigit(text.charAt(end)) || text.charAt(end) == '_')) {
            end++;
        }
        return end;
    }

    private static int position(String name, List<String> parameterNames) {
        if (name.equals(ROW_LIMIT)) {
            return PreparedQuery.ROW_LIMIT;
        }
        int index = parameterNames.indexOf(name);
        Preconditions.checkArgument(index >= 0, "NamedParameters.toPositional: :%s isn't a parameter", name);
        return index;
    }
}
