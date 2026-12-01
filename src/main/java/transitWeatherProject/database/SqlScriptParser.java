package transitWeatherProject.database;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import transitWeatherProject.exceptions.SchemaException;

// fixme: the script is split on ";" as plain text, with CREATE TRIGGER bodies special-cased,
//  and "--" comments are stripped as plain text, so "--" or ";" inside a string literal breaks it.
final class SqlScriptParser {

    private static final Pattern CREATE_TRIGGER =
            Pattern.compile("(?is)^\\s*CREATE\\s+(TEMP\\s+|TEMPORARY\\s+)?TRIGGER\\b.*");
    private static final Pattern ENDS_WITH_END = Pattern.compile("(?is).*\\bEND\\s*$");
    private static final String LINE_COMMENT = "--";
    private static final String STATEMENT_END = ";";

    private SqlScriptParser() {
    }

    static List<String> statements(String script, String source) {
        return splitStatements(stripComments(script), source);
    }

    private static String stripComments(String script) {
        StringBuilder withoutComments = new StringBuilder(script.length());
        for (String line : script.split("\\R")) {
            withoutComments.append(stripComment(line)).append('\n');
        }
        return withoutComments.toString();
    }

    private static String stripComment(String line) {
        int comment = line.indexOf(LINE_COMMENT);
        return comment >= 0 ? line.substring(0, comment) : line;
    }

    private static List<String> splitStatements(String script, String source) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String part : script.split(STATEMENT_END)) {
            current.append(part);
            String sql = current.toString().strip();
            if (isUnfinishedTrigger(sql)) {
                current.append(STATEMENT_END);
                continue;
            }
            if (!sql.isEmpty()) {
                statements.add(sql);
            }
            current.setLength(0);
        }
        requireNothingLeftOver(current, source);
        return statements;
    }

    private static boolean isUnfinishedTrigger(String sql) {
        return CREATE_TRIGGER.matcher(sql).matches() && !ENDS_WITH_END.matcher(sql).matches();
    }

    private static void requireNothingLeftOver(StringBuilder current, String source) {
        if (!current.toString().isBlank()) {
            throw new SchemaException(source + " ends inside an unterminated statement.");
        }
    }
}
