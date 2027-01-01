# Login Service

A JSON API that logs in the staff of a phone store and tells other programs who they are. It checks passwords with Spring Security, hands out signed JWTs, and lets managers add accounts and switch them off.

**Skills:** Java 17, Spring Boot, Spring Security (filter chain, roles, authentication provider, OAuth2 resource server), JWT (RS256, JWKS), refresh token rotation, bcrypt, JDBC with JdbcClient, H2, Bean Validation, JUnit 5, MockMvc, Maven

## Run it

Only managers can add accounts, so choose the first manager's login when you start it. It is only read when there are no accounts yet.

```bash
mvn package
MANAGER_EMAIL=mia@example.com MANAGER_PASSWORD='choose 12 or more characters' \
  java -jar target/login-service-1.0.0.jar
```

The API is then at http://localhost:8083. Log in from a second terminal:

```bash
curl http://localhost:8083/api/login -H "Content-Type: application/json" \
  -d '{"email": "mia@example.com", "password": "choose 12 or more characters"}'
```

Copy the `accessToken` from the answer and use it:

```bash
TOKEN=paste-it-here
curl http://localhost:8083/api/me -H "Authorization: Bearer $TOKEN"
curl http://localhost:8083/api/accounts -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"email": "ana@example.com", "name": "Ana Silva", "password": "another long password", "role": "STAFF"}'
```

The accounts and the signing key are kept in `data/`, which Git ignores. Delete that folder to start again. `DATA_DIR` moves it somewhere else.

## Addresses

| Address | Who | What it does |
|---|---|---|
| `POST /api/login` | Anyone | Trade an email and password for two tokens |
| `POST /api/refresh` | Anyone with a refresh token | Trade it for two new tokens |
| `POST /api/logout` | Anyone with a refresh token | End that session |
| `GET /api/me` | Logged in | Your own account |
| `PUT /api/me/password` | Logged in | Change your password |
| `GET /api/accounts` | Managers | List accounts |
| `POST /api/accounts` | Managers | Add an account |
| `PUT /api/accounts/2/active` | Managers | Switch an account on or off |
| `GET /.well-known/jwks.json` | Anyone | The public key for checking tokens |

Send `/api/refresh` without an `Authorization` header. An access token that has run out is refused there too.

## How it works

```
POST /api/login -> LoginThrottle -> Spring Security checks the password -> access token (5 minutes)
                                                                        -> refresh token (14 days)

GET /api/me     -> Spring Security checks the JWT and its role -> LoginApi
```

The access token is a JWT that goes with every request and is checked without the database. The refresh token is a random secret that is only used to get the next pair.

## Design choices

- **Tokens are signed with a key pair.** Other services check them with the public key, so they never hold anything that could make a token.
- **A refresh token works once.** If an old one comes back, two people hold it, so the session ends for both. A test sends one token 8 times at once, and exactly one request wins.
- **That session really ends.** The code deletes it and then throws an exception. Inside a transaction the exception would bring the session back, so there is no transaction there.
- **Tries are counted before the password is checked.** After 5 for one email, the rest wait up to 15 minutes. A test sends 40 wrong guesses on 8 threads, and only 5 are looked at.
- **Logging in does not reveal who has an account.** An unknown email, a wrong password and a switched off account get the same answer, and a password is hashed each time so they take about as long.
- **Passwords and refresh tokens are stored as hashes.** Passwords use bcrypt, which is slow on purpose. Refresh tokens are too random to guess, so SHA-256 is enough.
- **New addresses start out closed.** The security rules list what is open, and everything else needs a token.
- **The tests act like an attacker.** They send tokens that were changed, unsigned, out of date, signed with another key, or signed with the public key as a password.

## Limits

- There is no HTTPS, so the service only listens on your own computer.
- Logging out or switching an account off stops new tokens, but another service accepts an access token until it runs out, at most 5 minutes later.
- The wrong password count is in memory. It starts again when the service does, and two copies of the service would count separately.
- Somebody can keep another person from logging in by typing wrong passwords for their email.
- A program that sends the same refresh token twice by mistake has to log in again.
- There is no reset for a forgotten password.
