package transitWeatherProject.persistence;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;

import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Checks the holder of the database the application uses.
 */
class PersistenceTest {

    // A database that is never used: the holder only keeps it.
    private static Database unusedDatabase() {
        return (Database) Proxy.newProxyInstance(
            Database.class.getClassLoader(),
            new Class<?>[]{Database.class},
            (proxy, method, args) -> {
                throw new UnsupportedOperationException(method.getName());
            }
        );
    }

    // ---------- the database in use ----------

    @Test
    void theDatabaseSetIsTheOneInUse() {
        final Database database = unusedDatabase();

        Persistence.use(database);

        assertSame(database, Persistence.get());
    }

    @Test
    void settingAnotherDatabaseReplacesTheOneInUse() {
        final Database first = unusedDatabase();
        final Database second = unusedDatabase();

        Persistence.use(first);
        Persistence.use(second);

        assertSame(second, Persistence.get());
    }
}
