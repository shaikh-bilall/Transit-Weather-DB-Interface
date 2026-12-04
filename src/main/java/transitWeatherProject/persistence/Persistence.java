package transitWeatherProject.persistence;

import com.google.common.base.Preconditions;

/**
 * The database the application uses.
 */
public final class Persistence {

    private static Database database;

    // Prevents instantiation.
    private Persistence() {
    }

    /**
     * Sets the database the application uses.
     *
     * @param database the database
     */
    public static void use(
        final Database database
    ) {
        Preconditions.checkNotNull(
            database,
            "Persistence.use: database must not be null"
        );

        Persistence.database = database;
    }

    /**
     * @return the database the application uses
     */
    public static Database get() {
        Preconditions.checkState(
            database != null,
            "Persistence.get: a database must be registered first"
        );

        return database;
    }
}
