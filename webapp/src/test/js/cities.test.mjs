import assert from "node:assert/strict";
import test from "node:test";
import { CAPITALS, readRecent, recentFirst, recentOptions, saveRecent, splitMatch, toCities, withRecent } from "../../main/webapp/js/sundial/cities.js";

const city = (name, uf) => ({ city: name, uf });

function withStorage(storage, run) {
  globalThis.localStorage = storage;
  try { run(); } finally { delete globalThis.localStorage; }
}
const memory = (value = null) => ({ value, getItem() { return this.value; }, setItem(key, next) { this.value = next; } });

test("a busca mostra só cidades com estado e não repete a mesma cidade", () => {
  const found = [{ cidade: "Bonito", estado: "MS" }, { cidade: "Bonito", estado: "MS" }, { cidade: "Bonito", estado: "PE" }, { cidade: "Bonito", estado: "" }];
  assert.deepEqual(toCities(found), [city("Bonito", "MS"), city("Bonito", "PE")]);
});

test("a cidade atual vai para o começo das últimas, sem repetir", () => {
  const recent = ["A", "B", "C", "D", "E"].map(name => city(name, "SP"));
  assert.deepEqual(withRecent(recent, city("C", "SP")).map(item => item.city), ["C", "A", "B", "D"]);
  assert.deepEqual(withRecent(recent, city("A", "RJ")).map(item => item.city + item.uf), ["ARJ", "ASP", "BSP", "CSP"]);
});

test("a lista oferece no máximo três recentes e nunca a cidade que já está na tela", () => {
  const recent = ["A", "B", "C", "D"].map(name => city(name, "SP"));
  assert.deepEqual(recentOptions(recent, city("A", "SP")).map(item => item.city), ["B", "C", "D"]);
  assert.deepEqual(recentOptions(recent, null).map(item => item.city), ["A", "B", "C"]);
  assert.deepEqual(recentOptions([city("A", "SP")], city("A", "SP")), []);
});

test("na busca, a cidade recente sobe para o começo e as outras continuam na lista", () => {
  const found = [city("Campinas", "SP"), city("Campo Grande", "MS"), city("Campos", "RJ")];
  assert.deepEqual(recentFirst([city("Natal", "RN"), city("Campo Grande", "MS")], found).map(item => item.city), ["Campo Grande", "Campinas", "Campos"]);
});

test("a lista inicial tem uma capital por estado", () => {
  assert.equal(CAPITALS.length, 27);
  assert.equal(new Set(CAPITALS.map(({ uf }) => uf)).size, 27);
});

test("o trecho digitado é destacado mesmo sem acento e no meio do nome", () => {
  assert.deepEqual(splitMatch("São Paulo", "sao p"), ["", "São P", "aulo"]);
  assert.deepEqual(splitMatch("São José dos Campos", "camp"), ["São José dos ", "Camp", "os"]);
  assert.deepEqual(splitMatch("Sorocaba", "roc"), ["Sorocaba", "", ""]);
  assert.deepEqual(splitMatch("Sorocaba", ""), ["Sorocaba", "", ""]);
});

test("as últimas cidades sobrevivem ao navegador; dados estragados ou bloqueados viram lista vazia", () => {
  const storage = memory();
  withStorage(storage, () => { saveRecent([city("Santos", "SP")]); assert.deepEqual(readRecent(), [city("Santos", "SP")]); });
  for (const value of ["{", "{}", '[null,{"city":1}]']) withStorage(memory(value), () => assert.deepEqual(readRecent(), []));
  const blocked = () => { throw new Error("bloqueado"); };
  withStorage({ getItem: blocked, setItem: blocked }, () => { saveRecent([city("Santos", "SP")]); assert.deepEqual(readRecent(), []); });
});
