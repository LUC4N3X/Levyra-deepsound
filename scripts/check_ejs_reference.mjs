import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import vm from "node:vm";

const [libraryPath, corePath] = process.argv.slice(2);
assert.ok(libraryPath && corePath, "Expected verified EJS library and core paths");

const context = vm.createContext(Object.create(null));
const run = (source) => vm.runInContext(source, context, { timeout: 5000 });
run(readFileSync(libraryPath, "utf8"));
run(`
    globalThis.require = (name) => {
        if (name === "meriyah") return lib.meriyah;
        if (name === "astring") return lib.astring;
        throw new Error("Unsupported dependency: " + name);
    };
`);
run(readFileSync(corePath, "utf8"));

const result = JSON.parse(run(`JSON.stringify(jsc.default({
    type: "player",
    player: "(function(){ var fixture = 1; }).call(this);",
    requests: [
        { type: "sig", challenges: ["fixture"] },
        { type: "n", challenges: ["fixture"] }
    ],
    output_preprocessed: true
}))`));

assert.equal(result.type, "result");
assert.equal(typeof result.preprocessed_player, "string");
assert.ok(result.preprocessed_player.length > 0);
assert.equal(result.responses.length, 2);
for (const response of result.responses) {
    assert.equal(response.type, "error");
}

context.prepared = result.preprocessed_player;
const replay = JSON.parse(run(`JSON.stringify(jsc.default({
    type: "preprocessed",
    preprocessed_player: prepared,
    requests: [
        { type: "sig", challenges: ["fixture"] },
        { type: "n", challenges: ["fixture"] }
    ]
}))`));

assert.deepEqual(replay.responses, result.responses);
console.log("EJS reference: preprocessing, cached replay, and unsupported challenge handling passed");
