package com.manoj.repairs;

import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import java.io.IOException;
import java.sql.SQLException;
import java.time.Clock;
import org.h2.Driver;
import org.h2.jdbcx.JdbcConnectionPool;

/** Tomcat calls this when the app starts and stops. It opens the database once and shares it with every servlet. */
@WebListener
public class AppListener implements ServletContextListener {
    static final String DESK = "repairDesk";

    private JdbcConnectionPool pool;

    @Override
    public void contextInitialized(ServletContextEvent event) {
        ServletContext context = event.getServletContext();
        // The default is in web.xml. Docker and the tests use their own database.
        String url = System.getProperty("repair.db", context.getInitParameter("repair.db"));
        // H2 runs inside this app and listens on no port, so the database has no real password.
        pool = JdbcConnectionPool.create(url, "sa", "");
        RepairDesk desk = new RepairDesk(pool, Clock.systemDefaultZone());
        try {
            desk.createTables();
        } catch (SQLException | IOException e) {
            throw new IllegalStateException("Could not open the database " + url, e);
        }
        context.setAttribute(DESK, desk);
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (pool != null) pool.dispose();
        // Java keeps a list of database drivers. Left on it, this one would keep the stopped app in memory.
        Driver.unload();
    }
}
