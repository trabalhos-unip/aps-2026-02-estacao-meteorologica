// Gera activity-rules.json, com respostas das regras do site para o ActivityTest comparar.
// node activity-rules.mjs > activity-rules.json
import { ACTIVITIES, bestWindow, evaluate, toSample } from "../../../../../webapp/src/main/webapp/js/sundial/activities/rules.js";

// sequência fixa: rodar de novo dá o mesmo arquivo
let seed = 7;
const random = (low, high) => { seed = (seed * 16807) % 2147483647; return low + (seed / 2147483647) * (high - low); };
const pick = list => list[Math.floor(random(0, list.length))];

const days = Array.from({ length: 40 }, () => {
  const base = random(5, 32), damp = random(15, 95), wet = random(0, 90), breeze = random(0, 60);
  return Array.from({ length: 24 }, (_, clock) => ({
    clock, temperature: Math.round((base + random(-3, 6)) * 10) / 10, humidity: Math.round(Math.min(100, damp + random(-10, 10))),
    rainChance: Math.round(Math.max(0, wet + random(-40, 10))), wind: Math.round(Math.max(0, breeze + random(-15, 15))), code: pick([0, 1, 2, 3, 3, 51, 61, 80, 95]),
  }));
});

console.log(JSON.stringify(days.map(hours => {
  const samples = hours.map(toSample);
  return {
    hours: hours.map(hour => [hour.temperature, hour.humidity, hour.rainChance, hour.wind, hour.code]),
    levels: ACTIVITIES.map(activity => samples.map(sample => evaluate(activity, sample).level)),
    windows: ACTIVITIES.map(activity => { const found = bestWindow(activity, samples, 8); return found && [found.start, found.end, found.level]; }),
  };
})));
