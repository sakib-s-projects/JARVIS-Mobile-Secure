import test from "node:test";
import assert from "node:assert/strict";
import worker from "../src/index.js";

const SESSION = "A".repeat(43);
const GOOGLE_SUB = "108123456789012345678";
const GOOGLE_EMAIL = "jarvis.user@example.com";
const KEY = "A".repeat(43);

function mockDb({ email = GOOGLE_EMAIL, expiresAt = Date.now() + 60_000 } = {}) {
  const statements = [];
  return {
    statements,
    prepare(sql) {
      return {
        bind(...values) {
          statements.push({ sql, values });
          return {
            async first() {
              if (sql.includes("SELECT google_sub,expires_at FROM drive_sessions")) {
                return { google_sub: GOOGLE_SUB, expires_at: expiresAt };
              }
              if (sql.includes("SELECT email FROM drive_users")) {
                return email ? { email } : null;
              }
              return null;
            },
            async run() { return { success: true }; }
          };
        }
      };
    }
  };
}

async function requestConsent(options = {}) {
  const DB = mockDb(options);
  const env = {
    DB,
    GOOGLE_CLIENT_ID: "test-web-client.apps.googleusercontent.com",
    GOOGLE_REDIRECT_URI: "https://jarvis.example.workers.dev/oauth/google/callback",
    TOKEN_ENCRYPTION_KEY: KEY
  };
  const request = new Request("https://jarvis.example.workers.dev/oauth/google/start", {
    method: "GET",
    headers: { authorization: "Bearer " + SESSION }
  });
  const response = await worker.fetch(request, env, {});
  return { response, DB };
}

test("verified JARVIS session starts Drive consent for the same stored Google account", async () => {
  const { response, DB } = await requestConsent();
  assert.equal(response.status, 302);
  const location = new URL(response.headers.get("location"));
  assert.equal(location.hostname, "accounts.google.com");
  assert.equal(location.searchParams.get("login_hint"), GOOGLE_EMAIL);
  assert.equal(location.searchParams.get("scope"), "https://www.googleapis.com/auth/drive.file");
  assert.equal(location.searchParams.get("code_challenge_method"), "S256");
  assert.ok(DB.statements.some(s => s.sql.includes("INSERT INTO oauth_states")));
  assert.ok(DB.statements.some(s => s.sql.includes("SELECT email FROM drive_users")));
});

test("session cannot start Drive consent if its verified account email is unavailable", async () => {
  const { response } = await requestConsent({ email: "" });
  assert.equal(response.status, 409);
  assert.deepEqual(await response.json(), { error: "GOOGLE_ACCOUNT_EMAIL_UNAVAILABLE" });
});

test("expired JARVIS session cannot start Drive consent", async () => {
  const { response } = await requestConsent({ expiresAt: Date.now() - 1 });
  assert.equal(response.status, 401);
  assert.deepEqual(await response.json(), { error: "GOOGLE_IDENTITY_REQUIRED" });
});
