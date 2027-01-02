import test from "node:test";
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
const source = path => readFileSync(new URL("../src/" + path, import.meta.url), "utf8");

test("password reveal is an explicit independent, initially masked and non-submit control", () => {
  const field = source("components/PasswordField.jsx");
  assert.match(field, /useState\(false\)/);
  assert.match(field, /type=\{visible \? "text" : "password"\}/);
  assert.match(field, /type="button"/);
  assert.match(field, /aria-pressed=\{visible\}/);
  assert.match(field, /aria-controls=\{inputProps.id\}/);
  assert.match(field, /addEventListener\("submit", hide\)/);
  assert.match(field, /removeEventListener\("submit", hide\)/);
  assert.doesNotMatch(field, /localStorage|sessionStorage|console\.|fetch\(|axios/);
});
test("verification-first registration has no password; sign-in and account password fields use shared visibility controls", () => {
  const login = source("pages/LoginPage.jsx"), register=source("pages/RegisterPage.jsx"), account=source("pages/AccountSecurityPages.jsx");
  assert.match(login, /<PasswordField id="login-password"[\s\S]*?passwordLabel="password"/);
  assert.doesNotMatch(register, /register-password|<PasswordField/);
  assert.match(register,/one-time code/i);
  assert.match(register,/Continue to verification/);
  assert.equal((account.match(/<PasswordField /g)||[]).length, 6);
  assert.match(account,/passwordLabel="confirmation password"/);
  assert.match(account, /One-time code<input type="password"/);
  assert.doesNotMatch(source("pages/HostedValidationConsole.jsx"), /PasswordField/);
});
test("password visibility reserves input space and offers a 44px touch target", () => {
  const css=source("styles/passwordField.css");
  assert.match(css,/padding-inline-end:\s*3\.5rem/);
  assert.match(css,/width:\s*44px/);
  assert.match(css,/height:\s*44px/);
  assert.match(css,/:focus-visible/);
});
