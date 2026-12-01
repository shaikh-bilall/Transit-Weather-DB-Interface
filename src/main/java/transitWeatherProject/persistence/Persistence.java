package transitWeatherProject.persistence;

import com.google.common.base.Preconditions;

/**
 * The database the application uses. The entry point registers one at startup, so
 * which database is in use is decided in one place and nowhere else.
 */
public final class Persistence {

    private static Database database;

    private Persistence() {
    }

    public static void use(Database database) {
        Preconditions.checkNotNull(database, "Persistence.use: database must not be null");
        Persistence.database = database;
    }

    public static Database get() {
        Preconditions.checkState(database != null, "Persistence.get: a database must be registered first");
        return database;
    }
}
