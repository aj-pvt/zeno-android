#!/usr/bin/env node
// Compile the exact Kotlin AGSL source with Skia's RuntimeEffect parser. No Android device is implied.
const fs = require('fs');
const path = require('path');

const modulePath = process.env.ZENO_CANVASKIT_PATH || require.resolve('canvaskit-wasm/full');
const CanvasKitInit = require(modulePath);
const shaderFile = path.join(__dirname, '..', 'core', 'src', 'main', 'kotlin', 'com', 'zeno', 'assistant', 'core', 'organism', 'LiquidShader.kt');
const kotlin = fs.readFileSync(shaderFile, 'utf8');
const match = kotlin.match(/const val SOURCE = """([\s\S]*?)"""/);
if (!match) throw new Error('LiquidShader.SOURCE was not found');

(async () => {
  const kit = await CanvasKitInit({ locateFile: file => path.join(path.dirname(modulePath), file) });
  if (!kit.RuntimeEffect) throw new Error('CanvasKit was built without RuntimeEffect support');
  let error = '';
  const effect = kit.RuntimeEffect.Make(match[1], message => { error = message; });
  if (!effect) throw new Error(error || 'Skia could not compile the AGSL source');
  const uniforms = new Map();
  for (let index = 0; index < effect.getUniformCount(); index++) uniforms.set(effect.getUniformName(index), effect.getUniform(index));
  for (const name of ['R', 'B0', 'B1', 'B2', 'B3', 'B4', 'B5', 'B6', 'B7', 'AC', 'T', 'wob', 'hi', 'cr', 'gw', 'sceneScale', 'marchSteps']) {
    if (!uniforms.has(name)) throw new Error(`Missing uniform ${name}`);
  }
  if (!uniforms.get('marchSteps').isInteger) throw new Error('marchSteps must be an integer uniform');
  console.log(`Skia RuntimeEffect compiled the exact AGSL source (${uniforms.size} uniforms).`);
  effect.delete();
})().catch(error => { console.error(error.message || error); process.exit(1); });
