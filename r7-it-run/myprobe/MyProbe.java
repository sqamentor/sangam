import java.sql.*;
public class MyProbe {
    public static void main(String[] a) throws Exception {
        String base = a[0];
        for (int i = 0; i < 60; i++) { try (Connection c = DriverManager.getConnection(base, "nobody", "x")) { break; } catch (SQLException e) { if (String.valueOf(e.getMessage()).contains("Access denied") || String.valueOf(e.getMessage()).contains("RSA")) { System.out.println("PROBE server answering after " + i + " retries (unknown user, nothing cached): " + e.getMessage()); break; } Thread.sleep(2000); } }
        String[][] tries = {{"sangam", ""}, {"root", ""}, {"root", "&sslMode=trust"}, {"root", "&allowPublicKeyRetrieval=true"}, {"root", ""}};
        for (String[] t : tries) {
            try (Connection c = DriverManager.getConnection(base + t[1], t[0], "sangam")) {
                try (ResultSet rs = c.createStatement().executeQuery("SELECT CONCAT(CURRENT_USER(), ' ssl=', IFNULL((SELECT VARIABLE_VALUE FROM performance_schema.session_status WHERE VARIABLE_NAME='Ssl_cipher'),'?'))")) { rs.next(); System.out.println("PROBE ok user=" + t[0] + " opts=" + t[1] + " -> " + rs.getString(1)); }
                if (t[0].equals("root")) {
                    try (ResultSet rs = c.createStatement().executeQuery("SELECT CONCAT(user,'@',host,' ',plugin) FROM mysql.user WHERE user IN ('root','sangam') ORDER BY 1")) { while (rs.next()) System.out.println("PROBE account " + rs.getString(1)); }
                }
            } catch (SQLException e) {
                System.out.println("PROBE fail user=" + t[0] + " opts=" + t[1] + " -> " + e.getMessage());
            }
        }
    }
}
