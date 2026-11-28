import { execFile } from "node:child_process";
import { constants } from "node:fs";
import { access, mkdtemp, readFile, rm, writeFile } from "node:fs/promises";
import { homedir, tmpdir } from "node:os";
import { delimiter, join } from "node:path";
import { fileURLToPath } from "node:url";
import { promisify } from "node:util";

const execute = promisify(execFile);
const espeak = "espeak-ng";
const speechCache = join(homedir(), ".cache/byd-launcher");
const transcriber = fileURLToPath(new URL("./transcribe.py", import.meta.url));

async function onPath(binary) {
  for (const directory of (process.env.PATH ?? "").split(delimiter).filter(Boolean)) {
    try {
      await access(join(directory, binary), constants.X_OK);
      return true;
    } catch {
      // Continue looking for the installed binary.
    }
  }
  return false;
}

export function createLocalSpeech({
  python = process.env.LAUNCHER_VOSK_PYTHON ?? join(speechCache, "vosk-env/bin/python"),
  model = process.env.LAUNCHER_VOSK_MODEL ?? join(speechCache, "vosk-model-small-uz-0.22"),
} = {}) {
  const env = { ...process.env };
  delete env.DEEPSEEK_API_KEY;

  return {
    async available() {
      const [pythonReady, espeakReady, modelReady] = await Promise.all([
        access(python, constants.X_OK).then(() => true, () => false),
        onPath(espeak),
        access(join(model, "am/final.mdl"), constants.R_OK).then(() => true, () => false),
      ]);
      return pythonReady && espeakReady && modelReady;
    },

    async transcribe(wav, signal) {
      const directory = await mkdtemp(join(tmpdir(), "byd-speech-"));
      const audio = join(directory, "input.wav");
      try {
        await writeFile(audio, wav, { signal });
        const { stdout } = await execute(python, [transcriber, model, audio], {
          env,
          signal,
          timeout: 12_000,
          maxBuffer: 64 * 1024,
        });
        return stdout.trim();
      } finally {
        await rm(directory, { recursive: true, force: true });
      }
    },

    async speak(text, signal) {
      const directory = await mkdtemp(join(tmpdir(), "byd-speech-"));
      const input = join(directory, "reply.txt");
      const output = join(directory, "reply.wav");
      try {
        await writeFile(input, text.replace(/[*`#]/g, "").replace(/[‘’ʻʼ]/g, "'"), { signal });
        await execute(espeak, ["-v", "uz", "-b", "1", "-f", input, "-w", output], {
          env,
          signal,
          timeout: 6_000,
          maxBuffer: 64 * 1024,
        });
        return await readFile(output, { signal });
      } finally {
        await rm(directory, { recursive: true, force: true });
      }
    },
  };
}
