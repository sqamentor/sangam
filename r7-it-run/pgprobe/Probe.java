import liquibase.Contexts;
import liquibase.LabelExpression;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.DirectoryResourceAccessor;

/** r7-it decision 388 probe: applies one PostgreSQL baseline to a database and reports how it ends. */
public class Probe {
    public static void main(String[] a) throws Exception {
        try (var c = java.sql.DriverManager.getConnection(a[0], a[1], a[2])) {
            Database db = DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new JdbcConnection(c));
            try (Liquibase lb = new Liquibase("db/changelog/postgresql/sangam-0001-baseline.sql",
                    new DirectoryResourceAccessor(new java.io.File(a[3])), db)) {
                lb.update(new Contexts(), new LabelExpression());
                System.out.println("PROBE UPDATE OK (" + a[3] + ")");
            } catch (Exception e) {
                Throwable t = e;
                while (t.getCause() != null) t = t.getCause();
                System.out.println("PROBE UPDATE FAILED (" + a[3] + "): " + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }
    }
}
