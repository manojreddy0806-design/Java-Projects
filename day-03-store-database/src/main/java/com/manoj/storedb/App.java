package com.manoj.storedb;

import com.mysql.cj.jdbc.MysqlDataSource;
import java.io.IOException;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Map;
import java.util.TreeMap;
import javax.sql.DataSource;

/** Command line front end for the store database. */
public class App {
    private static final String USAGE = """
            Usage: java -jar target/store-database-1.0.0.jar <command>
              demo <sales>                      create the tables and fill them with made-up sales
              receive <store> <sku> <quantity>  add stock
              sell <store> <sku>=<quantity>...  record one sale
              stock <store> <sku>               show how many are left
              report <store> <yyyy-mm>          units and revenue by product
              tune <store> <yyyy-mm>            compare three versions of one query""";

    public static void main(String[] args) throws IOException {
        try {
            DataSource dataSource = connect(
                    env("DB_URL", "jdbc:mysql://localhost:3307/store"),
                    env("DB_USER", "store"),
                    env("DB_PASSWORD", "local-only"));
            System.out.println(run(dataSource, args));
        } catch (StoreException | IllegalArgumentException | DateTimeException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
            System.exit(1);
        }
    }

    static DataSource connect(String url, String user, String password) throws SQLException {
        MysqlDataSource dataSource = new MysqlDataSource();
        dataSource.setUrl(url);
        dataSource.setUser(user);
        dataSource.setPassword(password);
        dataSource.setRewriteBatchedStatements(true); // sends a batch as one large insert
        return dataSource;
    }

    static String run(DataSource dataSource, String... args) throws SQLException, IOException {
        StoreDatabase database = new StoreDatabase(dataSource);
        String command = args.length == 0 ? "" : args[0];
        if (command.equals("demo") && args.length == 2) {
            int sales = wholeNumber(args[1]);
            database.createTables();
            new DemoData(dataSource).load(sales);
            return "Loaded " + sales + " sales";
        }
        if (command.equals("receive") && args.length == 4) {
            database.receive(args[1], args[2], wholeNumber(args[3]));
            return args[2] + " in stock: " + database.stock(args[1], args[2]);
        }
        if (command.equals("sell") && args.length >= 3) {
            return "Saved sale " + database.sell(args[1], items(args), LocalDateTime.now());
        }
        if (command.equals("stock") && args.length == 3) {
            return args[2] + " in stock: " + database.stock(args[1], args[2]);
        }
        if (command.equals("report") && args.length == 3) {
            StringBuilder out = new StringBuilder("%-10s %7s %14s".formatted("Product", "Units", "Revenue"));
            for (ProductSales line : database.monthlyReport(args[1], YearMonth.parse(args[2]))) {
                out.append("%n%-10s %7d %14s".formatted(line.sku(), line.units(), "$" + line.revenue()));
            }
            return out.toString();
        }
        if (command.equals("tune") && args.length == 3) {
            StringBuilder out = new StringBuilder("%-35s %-6s %10s %7s".formatted("Query", "Plan", "Rows read", "Sales"));
            for (QueryTuning.Result r : new QueryTuning(dataSource).compare(args[1], YearMonth.parse(args[2]))) {
                out.append("%n%-35s %-6s %10d %7d".formatted(r.name(), r.plan(), r.rowsRead(), r.sales()));
            }
            return out.toString();
        }
        throw new IllegalArgumentException(USAGE);
    }

    /** Reads "IP15=1 CASE=2". A product given twice is added up. */
    private static Map<String, Integer> items(String[] args) {
        Map<String, Integer> items = new TreeMap<>();
        for (int i = 2; i < args.length; i++) {
            String[] parts = args[i].split("=", -1);
            if (parts.length != 2) throw new IllegalArgumentException("Expected sku=quantity but got: " + args[i]);
            items.merge(parts[0].toUpperCase(), wholeNumber(parts[1]), Integer::sum);
        }
        return items;
    }

    private static int wholeNumber(String text) {
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Expected a whole number but got: " + text);
        }
    }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
