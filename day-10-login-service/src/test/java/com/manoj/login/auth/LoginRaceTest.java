package com.manoj.login.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.manoj.login.TestAccounts;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;

/** Many requests at the same moment. */
@SpringBootTest
@ActiveProfiles("test")
@Import(TestAccounts.class)
class LoginRaceTest {
    private static final int THREADS = 8;

    @Autowired
    private LoginService logins;
    @Autowired
    private TestAccounts accounts;
    private final ExecutorService threads = Executors.newFixedThreadPool(THREADS);

    @BeforeEach
    void setUp() {
        accounts.reset();
    }

    @AfterEach
    void stopThreads() {
        threads.shutdownNow();
    }

    @Test
    void guessingInParallelGivesNoExtraTries() throws Exception {
        List<Callable<Boolean>> guesses = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            String guess = "wrong password " + i;
            guesses.add(() -> {
                try {
                    logins.login("ana@example.com", guess);
                    return fail("a wrong password was accepted");
                } catch (BadCredentialsException checked) {
                    return true;
                } catch (TooManyTriesException stopped) {
                    return false;
                }
            });
        }
        int checked = 0;
        for (Future<Boolean> result : threads.invokeAll(guesses)) {
            if (result.get()) checked++;
        }
        assertEquals(5, checked);
    }

    @Test
    void oneRefreshTokenUsedEightTimesAtOnceWorksOnce() throws Exception {
        for (int round = 0; round < 20; round++) {
            String token = logins.login("ana@example.com", TestAccounts.PASSWORD).refreshToken();
            CyclicBarrier together = new CyclicBarrier(THREADS);
            List<Callable<Boolean>> requests = new ArrayList<>();
            for (int i = 0; i < THREADS; i++) {
                requests.add(() -> {
                    together.await(10, TimeUnit.SECONDS);
                    try {
                        logins.refresh(token);
                        return true;
                    } catch (SessionEndedException refused) {
                        return false;
                    }
                });
            }
            int renewed = 0;
            for (Future<Boolean> result : threads.invokeAll(requests)) {
                if (result.get()) renewed++;
            }
            assertEquals(1, renewed);
            assertEquals(0, accounts.sessions(), "a token that was used twice ends its session");
        }
    }
}
