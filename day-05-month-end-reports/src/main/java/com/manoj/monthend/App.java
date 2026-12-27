package com.manoj.monthend;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;
import javax.sql.DataSource;
import oracle.jdbc.pool.OracleDataSource;

/** Command line front end for the month-end package. */
public class App {
    private static final String USAGE = """
            Usage: java -jar target/month-end-reports-1.0.0.jar <command>
              install                                        create the tables and the PL/SQL package
              demo                                           install, then add made-up sales for two months
              sell <store> <employee> <amount> <yyyy-mm-dd>  record a sale, or a return if negative
              assign <sale id> <employee>                    say who made a sale that has no employee
              sales <store> <yyyy-mm>                        sales minus returns, open or closed
              close <store> <yyyy-mm>                        close one store's month
              close-all <yyyy-mm>                            close every store that is ready
              reopen <store> <yyyy-mm>                       undo a close
              report <store> <yyyy-mm>                       show a closed month""";

    public static void main(String[] args) throws IOException {
        try {
            DataSource dataSource = connect(
                    env("DB_URL", "jdbc:oracle:thin:@//localhost:1522/FREEPDB1"),
                    env("DB_USER", "store"),
                    env("DB_PASSWORD", "local-only"));
            System.out.println(run(new MonthEnd(dataSource), args));
        } catch (ReportException | IllegalArgumentException | DateTimeException e) {
            System.err.println(e.getMessage());
            System.exit(2);
        } catch (SQLException e) {
            System.err.println("Database error: " + e.getMessage());
            System.exit(1);
        }
    }

    static DataSource connect(String url, String user, String password) throws SQLException {
        OracleDataSource dataSource = new OracleDataSource();
        dataSource.setURL(url);
        dataSource.setUser(user);
        dataSource.setPassword(password);
        return dataSource;
    }

    static String run(MonthEnd monthEnd, String... args) throws SQLException, IOException {
        String command = args.length == 0 ? "" : args[0];
        if (command.equals("install") && args.length == 1) {
            monthEnd.install();
            return "Installed";
        }
        if (command.equals("demo") && args.length == 1) {
            monthEnd.install();
            monthEnd.loadDemo();
            return "Loaded sales for 2026-01 and 2026-02";
        }
        if (command.equals("sell") && args.length == 5) {
            monthEnd.sell(args[1], args[2], new BigDecimal(args[3]), LocalDate.parse(args[4]).atTime(12, 0));
            return "Saved";
        }
        if (command.equals("assign") && args.length == 3) {
            monthEnd.assign(Long.parseLong(args[1]), args[2]);
            return "Sale " + args[1] + " now belongs to " + args[2];
        }
        if (command.equals("sales") && args.length == 3) {
            return money(monthEnd.netSales(args[1], YearMonth.parse(args[2])));
        }
        if (command.equals("close") && args.length == 3) {
            monthEnd.close(args[1], YearMonth.parse(args[2]));
            return "Closed " + args[2] + " for " + args[1];
        }
        if (command.equals("close-all") && args.length == 2) {
            return format(monthEnd.closeAll(YearMonth.parse(args[1])));
        }
        if (command.equals("reopen") && args.length == 3) {
            monthEnd.reopen(args[1], YearMonth.parse(args[2]));
            return "Reopened " + args[2] + " for " + args[1];
        }
        if (command.equals("report") && args.length == 3) {
            return format(monthEnd.report(args[1], YearMonth.parse(args[2])));
        }
        throw new IllegalArgumentException(USAGE);
    }

    private static String format(CloseAllResult result) {
        StringBuilder out = new StringBuilder("Stores closed: " + result.closed());
        for (CloseAllResult.Failure failure : result.failures()) {
            out.append("%nStill open: %s. %s".formatted(failure.store(), failure.reason()));
        }
        return out.toString();
    }

    static String format(MonthReport report) {
        StringBuilder out = new StringBuilder("%s, %s%n".formatted(report.store(), report.month()));
        out.append("%n%-12s %14d".formatted("Sales", report.salesCount()));
        out.append("%n%-12s %14s%s".formatted("Revenue", money(report.revenue()), change(report)));
        out.append("%n%-12s %14s".formatted("Expenses", money(report.expenses())));
        out.append("%n%-12s %14s".formatted("Commission", money(report.commission())));
        out.append("%n%-12s %14s%n".formatted("Profit", money(report.profit())));
        out.append("%n%-12s %14s %12s".formatted("Employee", "Sales", "Commission"));
        for (MonthReport.StaffLine line : report.staff()) {
            out.append("%n%-12s %14s %12s".formatted(line.name(), money(line.sales()), money(line.commission())));
        }
        return out.toString();
    }

    /** Empty when there is no closed month before, or nothing to compare with. */
    private static String change(MonthReport report) {
        BigDecimal before = report.previousRevenue();
        if (before == null || before.signum() <= 0) return "";
        BigDecimal percent = report.revenue().subtract(before).multiply(BigDecimal.valueOf(100))
                .divide(before, 1, RoundingMode.HALF_UP);
        return "  (%s%s%% on the month before)".formatted(percent.signum() > 0 ? "+" : "", percent);
    }

    private static String money(BigDecimal amount) { return "%.2f".formatted(amount); }

    private static String env(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }
}
