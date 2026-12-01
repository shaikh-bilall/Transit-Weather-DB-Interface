package transitWeatherProject.database;

import com.google.common.base.Preconditions;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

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

    static List<String> statements(String script) {
        Preconditions.checkNotNull(script, "SqlScriptParser.statements: script must not be null");
        return splitStatements(stripComments(script));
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

    private static List<String> splitStatements(String script) {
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
        Preconditions.checkState(current.toString().isBlank(),
                "SqlScriptParser.statements: script must not end inside a statement");
        return statements;
    }

    private static boolean isUnfinishedTrigger(String sql) {
        return CREATE_TRIGGER.matcher(sql).matches() && !ENDS_WITH_END.matcher(sql).matches();
    }
}
